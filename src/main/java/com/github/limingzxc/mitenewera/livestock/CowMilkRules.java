package com.github.limingzxc.mitenewera.livestock;

/** ADV-019 cow milk, with production and container facts supplied by the caller. */
public final class CowMilkRules {

    private static final int MAX_MILK = 100;
    private static final int MILK_PER_STANDARD_VOLUME = 25;
    public static final int INITIAL_MILK = MAX_MILK;

    private CowMilkRules() {}

    public static int clampMilk(int milk) {
        return Math.max(0, Math.min(milk, MAX_MILK));
    }

    public static Production produceGoods(int milk, int production) {
        if (production < 0) {
            throw new IllegalArgumentException("Production must be nonnegative");
        }
        int current = clampMilk(milk);
        return new Production(current + Math.min(production, MAX_MILK - current));
    }

    /** Both sides can check eligibility. Only the server consumes milk. */
    public static Milking tryMilk(int milk, boolean emptyContainer, int standardVolume, boolean serverSide) {
        if (standardVolume <= 0) {
            throw new IllegalArgumentException("Standard volume must be positive");
        }
        int current = clampMilk(milk);
        long cost = (long) standardVolume * MILK_PER_STANDARD_VOLUME;
        boolean eligible = emptyContainer && current >= cost;
        return new Milking(eligible, eligible && serverSide ? current - (int) cost : current);
    }

    public static final class Production {

        private final int milk;

        private Production(int milk) {
            this.milk = milk;
        }

        public int getMilk() {
            return milk;
        }

        public int getRemainingProduction() {
            return 0;
        }
    }

    public static final class Milking {

        private final boolean eligible;
        private final int remainingMilk;

        private Milking(boolean eligible, int remainingMilk) {
            this.eligible = eligible;
            this.remainingMilk = remainingMilk;
        }

        public boolean isEligible() {
            return eligible;
        }

        public int getRemainingMilk() {
            return remainingMilk;
        }
    }
}
