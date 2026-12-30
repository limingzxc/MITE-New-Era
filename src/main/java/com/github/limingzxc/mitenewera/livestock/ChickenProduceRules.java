package com.github.limingzxc.mitenewera.livestock;

/** ADV-019, one already due chicken production check. No scheduling, inventory or world access. */
public final class ChickenProduceRules {

    private static final int FEATHER_COST = 100;
    private static final int EGG_COST = 200;

    private ChickenProduceRules() {}

    public interface RandomSource {

        int nextInt(int bound);
    }

    /** Each non-empty outcome requests exactly one item. */
    public enum Outcome {

        NONE,
        STORE_FEATHER,
        DROP_FEATHER,
        LAY_EGG
    }

    /** Production already includes any gain for this check. The caller supplies the feather storage limit fact. */
    public static Decision evaluate(int production, boolean featherInventoryFull, RandomSource random) {
        if (production < 0 || random == null) {
            throw new IllegalArgumentException("Nonnegative production and a random source are required");
        }
        if (production >= FEATHER_COST && hit(random, 500)) {
            Outcome feather = featherInventoryFull ? Outcome.DROP_FEATHER : Outcome.STORE_FEATHER;
            return new Decision(feather, production - FEATHER_COST);
        }
        if (production >= EGG_COST && hit(random, 20)) {
            return new Decision(Outcome.LAY_EGG, production - EGG_COST);
        }
        return new Decision(Outcome.NONE, production);
    }

    /** ADV-019 specifies odds only. Zero is the provisional winning label for this isolated rule. */
    private static boolean hit(RandomSource random, int bound) {
        int value = random.nextInt(bound);
        if (value < 0 || value >= bound) {
            throw new IllegalArgumentException("Random draw must be in [0," + bound + ")");
        }
        return value == 0;
    }

    public static final class Decision {

        private final Outcome outcome;
        private final int remainingProduction;

        private Decision(Outcome outcome, int remainingProduction) {
            this.outcome = outcome;
            this.remainingProduction = remainingProduction;
        }

        public Outcome getOutcome() {
            return outcome;
        }

        public int getRemainingProduction() {
            return remainingProduction;
        }
    }
}
