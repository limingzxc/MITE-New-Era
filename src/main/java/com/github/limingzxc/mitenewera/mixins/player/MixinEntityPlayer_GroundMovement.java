package com.github.limingzxc.mitenewera.mixins.player;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.github.limingzxc.mitenewera.player.metabolism.FoodStatsBridge;

@Mixin(EntityPlayer.class)
public abstract class MixinEntityPlayer_GroundMovement {

    // Keep statistics. A rejected packet must not commit any of the six speculative costs.
    @Redirect(
        method = { "addMovementStat", "jump" },
        at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/EntityPlayer;addExhaustion(F)V"),
        require = 6,
        allow = 6)
    private void mitenewera$vanillaGroundExhaustion(EntityPlayer player, float amount) {
        if (!(player instanceof EntityPlayerMP) || player.worldObj.isRemote || !FoodStatsBridge.isEnabled()) {
            player.addExhaustion(amount);
        }
    }
}
