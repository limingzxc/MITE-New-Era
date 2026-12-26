package com.github.limingzxc.mitenewera.world.time;

/** DIFF-W-130. Budget for one active chunk selected by the scheduler. No entity or queue ticks are allocated. */
public final class ChunkCatchUpRules {

    private static final int MAX_DEBT = 768000;

    private ChunkCatchUpRules() {}

    public enum World {
        SINGLE_PLAYER_OVERWORLD,
        DEDICATED_OVERWORLD,
        OTHER_DIMENSION
    }

    public enum Forwarding {
        ENABLED,
        DISABLED,
        TOURNAMENT_FORBIDS
    }

    /**
     * The host supplies raw ages and squared distance in chunks. The normal random tick gate does not apply.
     * Project policy keeps the most recent window when the recorded age is older than the cap.
     */
    public static Plan plan(World world, Forwarding forwarding, long lastAge, long currentAge, long distanceSquared) {
        if (world == null || forwarding == null || lastAge < 0 || currentAge < 0 || distanceSquared < 0) {
            throw new IllegalArgumentException("World, forwarding policy, nonnegative ages and distance required");
        }
        if (lastAge == 0 || lastAge >= currentAge
            || forwarding != Forwarding.ENABLED
            || world == World.DEDICATED_OVERWORLD) {
            return new Plan(currentAge, 0, 0, false);
        }
        int debt = (int) Math.min(currentAge - lastAge, MAX_DEBT);
        int ticks = Math.min(debt, budget(distanceSquared));
        return new Plan(currentAge - debt, debt, ticks, world == World.SINGLE_PLAYER_OVERWORLD && debt >= 2000);
    }

    private static int budget(long distanceSquared) {
        if (distanceSquared <= 2) return 8000;
        if (distanceSquared <= 5) return 4000;
        if (distanceSquared <= 10) return 2000;
        if (distanceSquared <= 20) return 1000;
        if (distanceSquared <= 29) return 500;
        return 250;
    }

    /** Active-set partition count only. The scheduler owns the iteration order and selected remainder. */
    public static int partitions(double serverLoad) {
        if (!Double.isFinite(serverLoad) || serverLoad < 0) throw new IllegalArgumentException("Invalid server load");
        return serverLoad < .5 ? 1 : (int) ((serverLoad - .29) * 10);
    }

    public static final class Plan {

        private final long startAge;
        private final int debt;
        private final int ticks;
        private final boolean historicalWeather;

        private Plan(long startAge, int debt, int ticks, boolean historicalWeather) {
            this.startAge = startAge;
            this.debt = debt;
            this.ticks = ticks;
            this.historicalWeather = historicalWeather;
        }

        public long getStartAge() {
            return startAge;
        }

        public int getTicks() {
            return ticks;
        }

        /** Only commit this age after completing the planned work. A zero budget directly synchronizes the age. */
        public long getLastAgeAfterPass() {
            return startAge + ticks;
        }

        public int getRemainingDebt() {
            return debt - ticks;
        }

        /** The save marker depends on debt before this pass, even when the distance budget is smaller. */
        public boolean markForSave() {
            return debt >= 600;
        }

        public boolean requiresHistoricalWeather() {
            return historicalWeather;
        }

        /** Maximum work before the next historical age, weather and skylight sample. */
        public int getSliceLimit() {
            return historicalWeather ? Math.min(4000, ticks) : ticks;
        }
    }
}
