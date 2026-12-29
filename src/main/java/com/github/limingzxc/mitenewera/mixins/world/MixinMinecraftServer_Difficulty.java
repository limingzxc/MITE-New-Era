package com.github.limingzxc.mitenewera.mixins.world;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.EnumDifficulty;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(MinecraftServer.class)
public abstract class MixinMinecraftServer_Difficulty {

    @ModifyVariable(method = "func_147139_a", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 1)
    private EnumDifficulty mitenewera$ordinaryDifficulty(EnumDifficulty requested) {
        return EnumDifficulty.HARD;
    }
}
