package com.github.limingzxc.mitenewera.world.gen;

import java.util.Random;

/** W-013/076. Site choices depend solely on the seed and biome map, never on loaded chunks. */
final class CavernSites {

    interface Land {

        boolean allows(int chunkX, int chunkZ);
    }

    static final class Site {

        final int x;
        final int z;
        final long seed;
        final boolean legacy;
        final boolean mycelium;
        final boolean water;
        final boolean lava;

        private Site(int x, int z, long seed, boolean legacy, long distanceSquared, Random random) {
            this.x = x;
            this.z = z;
            this.seed = seed;
            this.legacy = legacy;
            mycelium = legacy || (distanceSquared >= 1500L * 1500 && random.nextInt(8) == 0);
            water = !mycelium && random.nextInt(3) > 0;
            lava = !mycelium && random.nextInt(3) > 0;
        }
    }

    private final long seed;
    private final long strideX;
    private final long strideZ;
    private final Land land;

    CavernSites(long seed, Land land) {
        this.seed = seed;
        this.land = land;
        Random random = new Random(seed);
        strideX = random.nextLong();
        strideZ = random.nextLong();
    }

    Site covering(int chunkX, int chunkZ) {
        for (int x = chunkX - 3; x <= chunkX; x++) {
            for (int z = chunkZ - 3; z <= chunkZ; z++) {
                Site site = origin(x, z);
                if (site != null) return site;
            }
        }
        return null;
    }

    Site origin(int x, int z) {
        // The project samples distance and biome at the center of a chunk.
        long dx = x * 16L + 8;
        long dz = z * 16L + 8;
        long distanceSquared = dx * dx + dz * dz;
        boolean legacy = seed == 1L && x == -14 && z == 29;
        if (!legacy && distanceSquared < 1000L * 1000) return null;
        long local = strideX * x ^ strideZ * z ^ seed;
        Random random = new Random(local);
        if (!legacy && random.nextInt(200) != 0) return null;
        if (!land.allows(x, z)) return null;
        if (!legacy) {
            // The exclusion is only the forward 3x3 square. Both coordinates strictly increase.
            for (int i = 1; i <= 3; i++) {
                for (int j = 1; j <= 3; j++) {
                    if (!land.allows(x + i, z + j) || origin(x + i, z + j) != null) return null;
                }
            }
        }
        return new Site(x, z, local, legacy, distanceSquared, random);
    }
}
