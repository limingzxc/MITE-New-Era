package com.github.limingzxc.mitenewera.world.ore;

import java.util.OptionalInt;
import java.util.Random;

/** WORLD-014 attempt budgets and the gate for one attempt in the generic biome decorator. */
public final class OreAttemptRules {

    private static final int GATE_BOUND = 10;

    private OreAttemptRules() {}

    /** Table columns are Overworld budget and Underworld base budget. A missing entry supplies no budget. */
    public enum Resource {

        DIRT(200, null),
        GRAVEL(200, 300),
        COAL(50, null),
        COPPER(40, 40),
        SILVER(10, 10),
        GOLD(20, 20),
        IRON(60, 60),
        MITHRIL(10, 10),
        ADAMANTIUM(null, 5),
        INFESTED_STONE(5, 50),
        REDSTONE(10, 10),
        DIAMOND(5, 5),
        LAPIS_LAZULI(5, 5);

        private final Integer overworld;
        private final Integer underworldBase;

        Resource(Integer overworld, Integer underworldBase) {
            this.overworld = overworld;
            this.underworldBase = underworldBase;
        }

        public OptionalInt overworldBudget() {
            return overworld == null ? OptionalInt.empty() : OptionalInt.of(overworld);
        }

        public OptionalInt underworldBudget(int offset) {
            if (underworldBase == null || (this == INFESTED_STONE && offset == 0)) {
                return OptionalInt.empty();
            }
            if (offset == 0 || this == GRAVEL) return OptionalInt.of(underworldBase);
            int budget = underworldBase * 8;
            return OptionalInt.of(this == ADAMANTIUM ? budget * 2 : budget);
        }
    }

    /** The caller may proceed past this gate on a hit. No further random values are consumed here. */
    public static boolean passesGate(Random random) {
        int draw = random.nextInt(GATE_BOUND);
        if (draw < 0 || draw >= GATE_BOUND) {
            throw new IllegalArgumentException("Random draw must be in [0,10)");
        }
        return draw == 0;
    }
}
