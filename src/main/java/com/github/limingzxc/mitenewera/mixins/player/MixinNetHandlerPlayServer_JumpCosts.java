package com.github.limingzxc.mitenewera.mixins.player;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.play.client.C03PacketPlayer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.github.limingzxc.mitenewera.player.action.MovementCostBridge;
import com.github.limingzxc.mitenewera.player.action.MovementEnergy;

/** B06-03 charges only the server's grounded, positive-rise movement packet branch. */
@Mixin(NetHandlerPlayServer.class)
public abstract class MixinNetHandlerPlayServer_JumpCosts {

    // Both C0B start and stop retain the requested direction. A depleted start becomes a stop.
    @Redirect(
        method = "processEntityAction(Lnet/minecraft/network/play/client/C0BPacketEntityAction;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/EntityPlayerMP;setSprinting(Z)V"),
        require = 2,
        allow = 2)
    private void mitenewera$sprintRequest(EntityPlayerMP player, boolean requested) {
        player.setSprinting(
            requested && MovementEnergy.of(player)
                .maySprint(player.capabilities.allowFlying));
    }

    @Redirect(
        method = "processPlayer(Lnet/minecraft/network/play/client/C03PacketPlayer;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/EntityPlayerMP;jump()V"),
        require = 1,
        allow = 1)
    private void mitenewera$chargeVerifiedJump(EntityPlayerMP player, C03PacketPlayer packet) {
        MovementCostBridge.jumpFromServerPlayerPacket(player, packet.func_149467_d() - player.posY);
    }
}
