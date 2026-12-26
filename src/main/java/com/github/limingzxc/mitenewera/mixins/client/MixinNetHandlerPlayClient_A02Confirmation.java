package com.github.limingzxc.mitenewera.mixins.client;

import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.play.server.S32PacketConfirmTransaction;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.github.limingzxc.mitenewera.testing.pair.A02DurabilityPairClient;

/** Records actual server confirmations during the isolated A02 two-client fixture. */
@Mixin(NetHandlerPlayClient.class)
public abstract class MixinNetHandlerPlayClient_A02Confirmation {

    @Inject(
        method = "handleConfirmTransaction(Lnet/minecraft/network/play/server/S32PacketConfirmTransaction;)V",
        at = @At("HEAD"),
        require = 1)
    private void mitenewera$recordA02Confirmation(S32PacketConfirmTransaction packet, CallbackInfo callback) {
        if ("a02-durability".equals(System.getProperty("mitenewera.pairScenario"))) {
            A02DurabilityPairClient.recordConfirmation(packet);
        }
    }
}
