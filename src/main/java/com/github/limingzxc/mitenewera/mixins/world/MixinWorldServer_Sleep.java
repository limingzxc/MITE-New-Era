package com.github.limingzxc.mitenewera.mixins.world;

import net.minecraft.world.WorldServer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.github.limingzxc.mitenewera.world.time.SleepBridge;

@Mixin(WorldServer.class)
public abstract class MixinWorldServer_Sleep {

    @Redirect(
        method = "tick",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/WorldServer;areAllPlayersAsleep()Z"),
        require = 1)
    private boolean mitenewera$simulate(WorldServer world) {
        if (!SleepBridge.enabled(world)) return world.areAllPlayersAsleep();
        SleepBridge.tick(world);
        return false;
    }
}
