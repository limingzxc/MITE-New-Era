package com.github.limingzxc.mitenewera.mixins.server;

import net.minecraft.server.MinecraftServer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.github.limingzxc.mitenewera.diagnostics.A01MixinDiagnostics;

/** Removable A01 probe; it has no gameplay or state mutation. */
@Mixin(MinecraftServer.class)
public final class MixinMinecraftServer_A01StartupProbe {

    @Inject(method = "run", at = @At("HEAD"), require = 1)
    private void mitenewera$a01ServerStartup(CallbackInfo callbackInfo) {
        A01MixinDiagnostics.record("server-run-head");
    }
}
