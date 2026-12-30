package com.github.limingzxc.mitenewera.mixins.block;

import java.util.Random;

import net.minecraft.block.BlockFarmland;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.github.limingzxc.mitenewera.world.agriculture.WheatField;

@Mixin(BlockFarmland.class)
public abstract class MixinBlockFarmland_Moisture {

    @Inject(method = "updateTick", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$wet(World world, int x, int y, int z, Random random, CallbackInfo ci) {
        new WheatField(world, x, y, z).tend(random);
        ci.cancel();
    }

    @Inject(method = "onFallenUpon", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$trample(World world, int x, int y, int z, Entity entity, float distance, CallbackInfo ci) {
        new WheatField(world, x, y, z).fall(entity, distance);
        ci.cancel();
    }
}
