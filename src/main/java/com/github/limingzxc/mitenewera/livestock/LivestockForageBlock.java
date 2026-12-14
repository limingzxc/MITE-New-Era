package com.github.limingzxc.mitenewera.livestock;

import java.util.Objects;

/** ADV-017: one observed block at an integer offset from the livestock. */
public enum LivestockForageBlock {

    GRASS,
    TALL_GRASS,
    PLANT_YELLOW,
    OTHER;

    public boolean isFoodFor(LivestockBreedingRules species, double height, int dx, int dy, int dz) {
        Objects.requireNonNull(species, "species");
        if (!Double.isFinite(height) || height < 0) {
            throw new IllegalArgumentException("height must be finite and nonnegative");
        }
        if (dx < -1 || dx > 1 || dz < -1 || dz > 1 || dy < -1 || dy > Math.floor(height)) {
            return false;
        }
        if (species == LivestockBreedingRules.COW) {
            return this == TALL_GRASS || this == PLANT_YELLOW;
        }
        return this == GRASS || this == TALL_GRASS;
    }
}
