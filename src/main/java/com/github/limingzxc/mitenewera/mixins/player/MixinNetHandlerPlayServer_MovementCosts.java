package com.github.limingzxc.mitenewera.mixins.player;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.play.client.C03PacketPlayer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.github.limingzxc.mitenewera.player.action.MovementCostBridge;

/** Forge 1.7.10 records the requested distance before checking collisions. A correction can still reject it. */
@Mixin(NetHandlerPlayServer.class)
public abstract class MixinNetHandlerPlayServer_MovementCosts {

    @Shadow
    public EntityPlayerMP playerEntity;
    @Shadow
    private double lastPosX;
    @Shadow
    private double lastPosY;
    @Shadow
    private double lastPosZ;

    @Redirect(
        method = "processPlayer(Lnet/minecraft/network/play/client/C03PacketPlayer;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/EntityPlayerMP;addMovementStat(DDD)V"),
        require = 1,
        allow = 1)
    private void mitenewera$deferMovementStat(EntityPlayerMP player, double dx, double dy, double dz) {
        if (!MovementCostBridge.replacesVanilla(player)) player.addMovementStat(dx, dy, dz);
    }

    // Only accepted, unmounted movement reaches handleFalling. lastPos still holds this packet's start.
    @Inject(
        method = "processPlayer(Lnet/minecraft/network/play/client/C03PacketPlayer;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/EntityPlayerMP;handleFalling(DZ)V"),
        require = 1,
        allow = 1)
    private void mitenewera$recordAcceptedMovement(C03PacketPlayer packet, CallbackInfo callback) {
        EntityPlayerMP player = playerEntity;
        if (MovementCostBridge.replacesVanilla(player)) {
            player.addMovementStat(player.posX - lastPosX, player.posY - lastPosY, player.posZ - lastPosZ);
        }
    }
}
