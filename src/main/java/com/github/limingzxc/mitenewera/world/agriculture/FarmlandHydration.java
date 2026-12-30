package com.github.limingzxc.mitenewera.world.agriculture;

import java.util.Objects;

/** FARM-001 / DIFF-W-032: the nearby-water step, before rainfall or drying. */
public final class FarmlandHydration {

    private static final int WATER_RADIUS = 4;
    private static final int FROZEN_RADIUS = 1;
    private static final int MOISTURE_MASK = 7;

    private FarmlandHydration() {}

    public enum Source {
        NONE,
        WATER,
        SNOW_LAYER,
        SNOW_BLOCK,
        ICE
    }

    @FunctionalInterface
    public interface Neighborhood {

        /** Read a non-null classification at an offset relative to the farmland block. */
        Source at(int dx, int dy, int dz);
    }

    public static boolean hasNearbyWater(Neighborhood neighborhood) {
        Objects.requireNonNull(neighborhood, "neighborhood");
        for (int dy = 0; dy <= 1; dy++) {
            for (int dx = -WATER_RADIUS; dx <= WATER_RADIUS; dx++) {
                for (int dz = -WATER_RADIUS; dz <= WATER_RADIUS; dz++) {
                    Source source = Objects.requireNonNull(neighborhood.at(dx, dy, dz), "source");
                    if (source == Source.WATER) {
                        return true;
                    }
                    if (source != Source.NONE && Math.abs(dx) <= FROZEN_RADIUS && Math.abs(dz) <= FROZEN_RADIUS) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** Fill only the low three bits. A miss leaves the input intact for later weather checks. */
    public static int applyNearbyWater(int metadata, Neighborhood neighborhood) {
        if (metadata < 0 || metadata > 15) {
            throw new IllegalArgumentException("Farmland metadata must be in 0..15: " + metadata);
        }
        return hasNearbyWater(neighborhood) ? metadata | MOISTURE_MASK : metadata;
    }
}
