package com.github.limingzxc.mitenewera.mixins.entity;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.potion.Potion;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.github.limingzxc.mitenewera.player.action.ActionCosts;
import com.github.limingzxc.mitenewera.player.combat.CombatBridge;
import com.github.limingzxc.mitenewera.player.effect.StatusEffectRules;
import com.github.limingzxc.mitenewera.player.metabolism.FoodStatsBridge;

@Mixin(Potion.class)
public abstract class MixinPotion_EarlyEffects {

    @Inject(method = "isReady", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$interval(int ticks, int amplifier, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this == Potion.poison && FoodStatsBridge.isEnabled()) cir.setReturnValue(
            StatusEffectRules.isReady(new StatusEffectRules.Effect(StatusEffectRules.Type.POISON, amplifier, ticks)));
    }

    @Inject(method = "performEffect", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$effect(EntityLivingBase entity, int amplifier, CallbackInfo ci) {
        if (!FoodStatsBridge.isEnabled()) return;
        if ((Object) this == Potion.poison) {
            if (!entity.worldObj.isRemote) entity.attackEntityFrom(CombatBridge.POISON, 1);
            ci.cancel();
        } else if ((Object) this == Potion.hunger && entity instanceof EntityPlayer) {
            ActionCosts.charge((EntityPlayer) entity, .025f * (amplifier + 1));
            ci.cancel();
        }
    }
}
