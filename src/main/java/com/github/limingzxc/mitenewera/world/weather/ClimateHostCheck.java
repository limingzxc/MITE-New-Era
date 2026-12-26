package com.github.limingzxc.mitenewera.world.weather;

import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;

import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;

public final class ClimateHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "F08-02-biome-climate";
    }

    @Override
    public void verify(HostTestContext context) {
        World world = context.getWorld();
        if (WorldClimate.read(world, 8, 8) != BiomeClimate.PLAINS) throw new AssertionError("Expected test plains");
        check(BiomeGenBase.plains, BiomeClimate.PLAINS);
        check(BiomeGenBase.desert, BiomeClimate.DESERT);
        check(BiomeGenBase.forest, BiomeClimate.FOREST);
        check(BiomeGenBase.taiga, BiomeClimate.TAIGA);
        check(BiomeGenBase.swampland, BiomeClimate.SWAMP);
        check(BiomeGenBase.jungle, BiomeClimate.JUNGLE);
        try {
            WorldClimate.fromBiome(BiomeGenBase.desertHills);
            throw new AssertionError("Unmapped variant silently inherited the desert profile");
        } catch (IllegalArgumentException expected) {
            // Base and variant biomes are distinct host identities.
        }
        int far = 160000;
        if (world.blockExists(far, 0, far)) throw new AssertionError("Test needs an unloaded column");
        if (WorldClimate.findLoaded(world, far, far)
            .isPresent() || world.blockExists(far, 0, far)) {
            throw new AssertionError("Optional lookup must leave unmapped terrain unloaded");
        }
        try {
            WorldClimate.read(world, far, far);
            throw new AssertionError("Read unloaded biome");
        } catch (IllegalArgumentException expected) {
            if (world.blockExists(far, 0, far)) throw new AssertionError("Climate lookup loaded a chunk");
        }
    }

    private static void check(BiomeGenBase biome, BiomeClimate expected) {
        float temperature = biome.temperature;
        float rainfall = biome.rainfall;
        if (WorldClimate.fromBiome(biome) != expected) throw new AssertionError("Expected " + expected);
        if (temperature != biome.temperature || rainfall != biome.rainfall) throw new AssertionError("Mutated biome");
    }
}
