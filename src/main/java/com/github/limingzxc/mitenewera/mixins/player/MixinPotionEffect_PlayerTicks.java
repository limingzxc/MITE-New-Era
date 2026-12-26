package com.github.limingzxc.mitenewera.mixins.player;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.github.limingzxc.mitenewera.player.effect.PlayerEffectTicks;
import com.github.limingzxc.mitenewera.player.metabolism.FoodStatsBridge;

/** Only replace the periodic action. Forge owns duration, expiry, storage and replication. */
@Mixin(PotionEffect.class)
public abstract class MixinPotionEffect_PlayerTicks {

    @Redirect(
        method = "onUpdate",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/potion/Potion;isReady(II)Z"),
        require = 1,
        allow = 1)
    private boolean mitenewera$periodicAction(Potion potion, int duration, int amplifier, EntityLivingBase owner) {
        if (owner instanceof EntityPlayer && FoodStatsBridge.isEnabled()
            && PlayerEffectTicks.handle((EntityPlayer) owner, potion, duration, amplifier)) return false;
        return potion.isReady(duration, amplifier);
    }
}
