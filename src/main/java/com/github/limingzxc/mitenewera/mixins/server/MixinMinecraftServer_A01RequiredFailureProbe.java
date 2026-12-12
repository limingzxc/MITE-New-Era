package com.github.limingzxc.mitenewera.mixins.server;

import net.minecraft.server.MinecraftServer;

import org.spongepowered.asm.mixin.Dynamic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Only selected by the explicit disposable-server failure drill, never by default. */
@Mixin(MinecraftServer.class)
public abstract class MixinMinecraftServer_A01RequiredFailureProbe {

    @Dynamic("Deliberately absent target for the opt-in A01 required-injection failure drill")
    @Inject(method = "mitenewera$missingRequiredTarget", at = @At("HEAD"), remap = false, require = 1)
    private void mitenewera$a01RequiredFailure(CallbackInfo callbackInfo) {
        throw new AssertionError("The deliberately absent A01 target unexpectedly exists");
    }
}
