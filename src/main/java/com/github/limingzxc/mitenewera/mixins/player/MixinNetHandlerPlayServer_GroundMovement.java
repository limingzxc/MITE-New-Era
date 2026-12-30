package com.github.limingzxc.mitenewera.mixins.player;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.play.client.C03PacketPlayer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.github.limingzxc.mitenewera.player.action.GroundMovementBridge;

@Mixin(NetHandlerPlayServer.class)
public abstract class MixinNetHandlerPlayServer_GroundMovement {

    @Shadow
    public EntityPlayerMP playerEntity;
    @Shadow
    private double lastPosX;
    @Shadow
    private double lastPosY;
    @Unique
    private boolean mitenewera$grounded;

    @Inject(method = "processPlayer", at = @At("HEAD"), require = 1)
    private void mitenewera$before(C03PacketPlayer packet, CallbackInfo ci) {
        mitenewera$grounded = playerEntity.onGround;
    }

    @Shadow
    private double lastPosZ;

    // addMovementStat is still speculative. Only the accepted path reaches handleFalling.
    @Inject(
        method = "processPlayer",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/EntityPlayerMP;handleFalling(DZ)V"),
        require = 1,
        allow = 1)
    private void mitenewera$acceptedMovement(C03PacketPlayer packet, CallbackInfo callback) {
        GroundMovementBridge.acceptedMove(playerEntity, lastPosX, lastPosY, lastPosZ, mitenewera$grounded);
    }
}
