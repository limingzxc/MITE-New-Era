package com.github.limingzxc.mitenewera.mixins.player;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Slice;

import com.github.limingzxc.mitenewera.player.metabolism.FoodStatsBridge;

@Mixin(EntityPlayer.class)
public abstract class MixinEntityPlayer_GroundMovement {

    // Keep distance statistics and the two earlier water branches. The packet may still be rolled back here.
    @Redirect(
        method = "addMovementStat",
        slice = @Slice(
            from = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/EntityPlayer;isSprinting()Z")),
        at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/EntityPlayer;addExhaustion(F)V"),
        require = 2,
        allow = 2)
    private void mitenewera$vanillaGroundExhaustion(EntityPlayer player, float amount) {
        if (!(player instanceof EntityPlayerMP) || player.worldObj.isRemote || !FoodStatsBridge.isEnabled()) {
            player.addExhaustion(amount);
        }
    }
}
