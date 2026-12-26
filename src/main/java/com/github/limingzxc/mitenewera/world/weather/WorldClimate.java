package com.github.limingzxc.mitenewera.world.weather;

import java.util.Optional;

import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;

/** Read-only climate mapping for known host identities. No registry or shared biome writes. */
public final class WorldClimate {

    private WorldClimate() {}

    public static BiomeClimate read(World world, int x, int z) {
        if (!world.blockExists(x, 0, z)) throw new IllegalArgumentException("Climate requires a loaded column");
        return fromBiome(world.getBiomeGenForCoords(x, z));
    }

    /** Continuous player updates must also work outside the mapped biome set. */
    public static Optional<BiomeClimate> findLoaded(World world, int x, int z) {
        if (!world.blockExists(x, 0, z)) return Optional.empty();
        return Optional.ofNullable(lookup(world.getBiomeGenForCoords(x, z)));
    }

    static BiomeClimate fromBiome(BiomeGenBase biome) {
        BiomeClimate climate = lookup(biome);
        if (climate == null) throw new IllegalArgumentException("No documented climate mapping for this host biome");
        return climate;
    }

    private static BiomeClimate lookup(BiomeGenBase biome) {
        if (biome == BiomeGenBase.plains) return BiomeClimate.PLAINS;
        if (biome == BiomeGenBase.desert) return BiomeClimate.DESERT;
        if (biome == BiomeGenBase.forest) return BiomeClimate.FOREST;
        if (biome == BiomeGenBase.taiga) return BiomeClimate.TAIGA;
        if (biome == BiomeGenBase.swampland) return BiomeClimate.SWAMP;
        if (biome == BiomeGenBase.jungle) return BiomeClimate.JUNGLE;
        return null;
    }
}
