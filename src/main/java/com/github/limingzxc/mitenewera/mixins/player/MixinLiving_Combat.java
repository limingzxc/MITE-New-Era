package com.github.limingzxc.mitenewera.mixins.player;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.DamageSource;
import net.minecraftforge.common.ForgeHooks;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.github.limingzxc.mitenewera.player.combat.CombatBridge;

@Mixin(EntityLivingBase.class)
public abstract class MixinLiving_Combat implements CombatBridge.Access {

    @Shadow
    protected float lastDamage;
    @Unique
    private boolean mitenewera$prevented;
    @Unique
    private int mitenewera$pushTick = Integer.MIN_VALUE;
    @Unique
    private boolean mitenewera$pushed;

    @Override
    public void mitenewera$prevented() {
        mitenewera$prevented = true;
    }

    // Apply initial bases before the constructor fills health. Saved attributes and
    // individual spawn modifiers are applied later by the normal entity lifecycle.
    @Inject(
        method = "<init>",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/entity/EntityLivingBase;applyEntityAttributes()V",
            shift = At.Shift.AFTER),
        require = 1,
        allow = 1)
    private void mitenewera$initialAttributes(CallbackInfo ci) {
        CombatBridge.initialAttributes((EntityLivingBase) (Object) this);
    }

    // EntityPlayer calls this hook before passing the same hit to its parent.
    @Redirect(
        method = "attackEntityFrom",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraftforge/common/ForgeHooks;onLivingAttack(Lnet/minecraft/entity/EntityLivingBase;Lnet/minecraft/util/DamageSource;F)Z",
            remap = false),
        require = 1)
    private boolean mitenewera$singleAttack(EntityLivingBase target, DamageSource source, float amount) {
        return !(target instanceof EntityPlayer && CombatBridge.active(target))
            && ForgeHooks.onLivingAttack(target, source, amount);
    }

    @ModifyVariable(
        method = "attackEntityFrom",
        at = @At(value = "FIELD", target = "Lnet/minecraft/entity/EntityLivingBase;limbSwingAmount:F"),
        ordinal = 0,
        argsOnly = true,
        require = 1)
    private float mitenewera$minimum(float amount) {
        return amount > 0 && CombatBridge.active((EntityLivingBase) (Object) this) ? Math.max(1, amount) : amount;
    }

    // Enter after immunity and helmet checks. A weak blow can push, but cannot enter the hurt window.
    @Inject(
        method = "attackEntityFrom",
        at = @At(value = "FIELD", target = "Lnet/minecraft/entity/EntityLivingBase;limbSwingAmount:F"),
        cancellable = true,
        require = 1)
    private void mitenewera$push(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        EntityLivingBase target = (EntityLivingBase) (Object) this;
        if (!CombatBridge.active(target)) return;
        mitenewera$prevented = false;
        mitenewera$pushed = false;
        if (!(amount > 0) || !Float.isFinite(amount)) {
            cir.setReturnValue(false);
            return;
        }
        boolean weak = CombatBridge.weak(source);
        Entity attacker = source.getEntity();
        if (attacker != null
            && (mitenewera$pushTick == Integer.MIN_VALUE || target.ticksExisted - mitenewera$pushTick >= 10)) {
            double dx = attacker.posX - target.posX, dz = attacker.posZ - target.posZ;
            if (dx * dx + dz * dz < 1e-4) dx = .01;
            double oldX = target.motionX, oldY = target.motionY, oldZ = target.motionZ;
            target.knockBack(attacker, weak ? .6f : 1f, dx, dz);
            if (oldX != target.motionX || oldY != target.motionY || oldZ != target.motionZ) {
                if (weak) {
                    target.motionX = oldX + (target.motionX - oldX) * .6;
                    target.motionY = oldY + (target.motionY - oldY) * .6;
                    target.motionZ = oldZ + (target.motionZ - oldZ) * .6;
                }
                target.velocityChanged = true;
                mitenewera$pushTick = target.ticksExisted;
                mitenewera$pushed = true;
            }
        }
        if (weak) cir.setReturnValue(mitenewera$pushed);
    }

    @Redirect(
        method = "attackEntityFrom",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/entity/EntityLivingBase;knockBack(Lnet/minecraft/entity/Entity;FDD)V"),
        require = 1)
    private void mitenewera$avoidDoublePush(EntityLivingBase target, Entity attacker, float strength, double x,
        double z) {
        if (!CombatBridge.active(target)) target.knockBack(attacker, strength, x, z);
    }

    @Inject(method = "damageEntity", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$defend(DamageSource source, float amount, CallbackInfo ci) {
        if (CombatBridge.apply((EntityLivingBase) (Object) this, source, amount)) ci.cancel();
    }

    @Inject(method = "attackEntityFrom", at = @At("RETURN"), require = 1)
    private void mitenewera$clearLastDamage(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if (mitenewera$prevented) {
            lastDamage = 0;
            mitenewera$prevented = false;
        }
    }
}
