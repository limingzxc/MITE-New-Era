package com.github.limingzxc.mitenewera.mixins.player;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.DamageSource;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.github.limingzxc.mitenewera.player.combat.CombatBridge;

@Mixin(EntityPlayer.class)
public abstract class MixinPlayer_Combat {

    @Redirect(
        method = "attackTargetEntityWithCurrentItem",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/entity/Entity;attackEntityFrom(Lnet/minecraft/util/DamageSource;F)Z"),
        require = 1)
    private boolean mitenewera$melee(Entity target, DamageSource source, float amount) {
        return CombatBridge.strike((EntityPlayer) (Object) this, target, source, amount);
    }

    @Redirect(
        method = "attackTargetEntityWithCurrentItem",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/EntityPlayer;addExhaustion(F)V"),
        require = 1)
    private void mitenewera$noSecondCharge(EntityPlayer player, float amount) {
        if (!CombatBridge.active(player)) player.addExhaustion(amount);
    }

    // R196 scales explosions once. Forge's general hard difficulty multiplier would also
    // multiply mob damage and apply a second 1.5x to explosions.
    @Redirect(
        method = "attackEntityFrom",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/util/DamageSource;isDifficultyScaled()Z"),
        require = 1,
        allow = 1)
    private boolean mitenewera$ordinaryDamage(DamageSource source) {
        return !CombatBridge.active((EntityPlayer) (Object) this) && source.isDifficultyScaled();
    }

    @ModifyVariable(method = "attackEntityFrom", at = @At("HEAD"), ordinal = 0, argsOnly = true, require = 1)
    private float mitenewera$explosion(float amount, DamageSource source, float original) {
        return source.isExplosion() && CombatBridge.active((EntityPlayer) (Object) this) ? amount * 1.5f : amount;
    }

    @Inject(method = "damageEntity", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$playerDefense(DamageSource source, float amount, CallbackInfo ci) {
        if (CombatBridge.apply((EntityPlayer) (Object) this, source, amount)) ci.cancel();
    }
}
