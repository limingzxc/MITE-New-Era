package com.github.limingzxc.mitenewera.mixins.client;

import net.minecraft.client.Minecraft;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.github.limingzxc.mitenewera.diagnostics.A01MixinDiagnostics;

/** Client-only removable A01 probe; it is never placed on the server classpath. */
@Mixin(Minecraft.class)
public final class MixinMinecraft_A01StartupProbe {

    @Inject(method = "startGame", at = @At("HEAD"), require = 1)
    private void mitenewera$a01ClientStartup(CallbackInfo callbackInfo) {
        A01MixinDiagnostics.record("client-startGame-head");
    }
}
