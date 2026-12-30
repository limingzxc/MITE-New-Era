package com.github.limingzxc.mitenewera.mixins.world;

import java.util.Random;

import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeDecorator;
import net.minecraft.world.gen.feature.WorldGenerator;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.github.limingzxc.mitenewera.world.ore.EarlyDeposits;
import com.github.limingzxc.mitenewera.world.ore.OreAttemptRules.Resource;

/** TerrainGen.generateOre already accepted the event. Leave shoreline patches and other dimensions alone. */
@Mixin(BiomeDecorator.class)
public abstract class MixinBiomeDecorator_EarlyDeposits {

    @Shadow
    public World currentWorld;
    @Shadow
    public Random randomGenerator;
    @Shadow
    public int chunk_X;
    @Shadow
    public int chunk_Z;
    @Shadow
    public WorldGenerator gravelGen;
    @Shadow
    public WorldGenerator coalGen;

    @Inject(method = "genStandardOre1", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$earlySeams(int count, WorldGenerator generator, int min, int max, CallbackInfo ci) {
        if (currentWorld.isRemote || currentWorld.provider.dimensionId != 0) return;
        if (generator == gravelGen) EarlyDeposits
            .place(Resource.GRAVEL, Blocks.gravel, currentWorld, randomGenerator, chunk_X >> 4, chunk_Z >> 4);
        else if (generator == coalGen) EarlyDeposits
            .place(Resource.COAL, Blocks.coal_ore, currentWorld, randomGenerator, chunk_X >> 4, chunk_Z >> 4);
        else return;
        ci.cancel();
    }
}
