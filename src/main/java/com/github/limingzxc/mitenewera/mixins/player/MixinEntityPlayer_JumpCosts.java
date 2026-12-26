package com.github.limingzxc.mitenewera.mixins.player;

import net.minecraft.entity.player.EntityPlayer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.github.limingzxc.mitenewera.player.action.MovementCostBridge;

/** B06-03 replaces native jump exhaustion only while processing a verified server movement packet edge. */
@Mixin(EntityPlayer.class)
public abstract class MixinEntityPlayer_JumpCosts {

    @Redirect(
        method = "jump",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/EntityPlayer;addExhaustion(F)V"),
        require = 2,
        allow = 2)
    private void mitenewera$replacePacketJumpExhaustion(EntityPlayer player, float amount) {
        if (!MovementCostBridge.replacesVanillaJumpExhaustion(player)) player.addExhaustion(amount);
    }
}
