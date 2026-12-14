package com.github.limingzxc.mitenewera.fishing;

import java.util.Objects;
import java.util.Random;

/** G03-02 / ADV-020. Checks the environment for one potential bite. */
public final class FishingWaterRules {

    private FishingWaterRules() {}

    /** Classify full water first, including any still water that is full. */
    public enum Kind {
        AIR,
        FULL_WATER,
        STILL_WATER,
        OTHER
    }

    public static final class Cell {

        private final Kind kind;
        private final int metadata;

        public Cell(Kind kind, int metadata) {
            this.kind = Objects.requireNonNull(kind);
            this.metadata = metadata;
        }

        private boolean isHabitat() {
            return kind == Kind.FULL_WATER || (kind == Kind.STILL_WATER && metadata == 8);
        }
    }

    /** All coordinates are offsets from the hook's detection cell. */
    public interface Environment {

        Cell cellAt(int dx, int dy, int dz);

        boolean isReachableFromHook(int dx, int dy, int dz);
    }

    public static boolean isEligible(Environment environment, Random random) {
        if (environment.cellAt(0, 0, 0).kind != Kind.FULL_WATER) return false;
        if (environment.cellAt(0, 1, 0).kind != Kind.AIR) return false;

        // Local draw order for reproducible sampling. ADV-020 specifies only the ranges.
        int dx = random.nextInt(7) - 3;
        int dy = random.nextInt(4) - 3;
        int dz = random.nextInt(7) - 3;
        return environment.cellAt(dx, dy, dz)
            .isHabitat() && environment.isReachableFromHook(dx, dy, dz);
    }
}
