package com.github.limingzxc.mitenewera.mixins.client;

import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.play.server.S1FPacketSetExperience;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.github.limingzxc.mitenewera.player.progression.ProgressionBridge;

/** S1F has only a signed short total and no player identity. The existing full snapshot supplies all three fields. */
@Mixin(NetHandlerPlayClient.class)
public abstract class MixinNetHandlerPlayClient_Experience {

    @Inject(method = "handleSetExperience", at = @At("HEAD"), cancellable = true, require = 1, allow = 1)
    private void mitenewera$ignoreNarrowProjection(S1FPacketSetExperience packet, CallbackInfo callback) {
        if (ProgressionBridge.isEnabled()) callback.cancel();
    }
}
