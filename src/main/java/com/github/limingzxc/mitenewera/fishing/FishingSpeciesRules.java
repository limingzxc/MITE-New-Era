package com.github.limingzxc.mitenewera.fishing;

import java.util.Objects;

/** G03-13 / ADV-022. Selects a fish given the outcome of the initial 80% ordinary-fish draw. */
public final class FishingSpeciesRules {

    private FishingSpeciesRules() {}

    public enum Species {
        ORDINARY,
        LARGE
    }

    public enum BlockKind {
        DIRT,
        GRASS,
        SAND,
        OTHER
    }

    public interface Environment {

        boolean isOcean();

        /** Offsets from the scan origin supplied by the caller. */
        BlockKind blockAt(int dx, int dy, int dz);
    }

    public static Species select(boolean directOrdinary, Environment environment) {
        if (directOrdinary || !environment.isOcean()) return Species.ORDINARY;

        for (int dx = -16; dx <= 16; dx++) {
            for (int dz = -16; dz <= 16; dz++) {
                for (int dy = -3; dy <= 0; dy++) {
                    BlockKind block = Objects.requireNonNull(environment.blockAt(dx, dy, dz));
                    if (block == BlockKind.DIRT || block == BlockKind.GRASS || block == BlockKind.SAND) {
                        return Species.ORDINARY;
                    }
                }
            }
        }
        return Species.LARGE;
    }
}
