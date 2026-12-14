package com.github.limingzxc.mitenewera.livestock;

import java.util.Objects;

/** G03-16: one caller-scheduled, server-side cow wellness and production cycle. */
public final class CowWellnessCycleRules {

    private static final int CYCLE_GATE_BOUND = 10;
    private static final float POSITIVE_STEP = .1f;
    private static final float NEGATIVE_STEP = .005f;

    private CowWellnessCycleRules() {}

    @FunctionalInterface
    public interface RandomSource {

        int nextInt(int bound);
    }

    public enum Outcome {

        NOT_SERVER_CYCLE,
        RANDOM_MISS,
        UPDATED
    }

    /** Environment facts are resolved by the caller and are not queried here. */
    public static final class Environment {

        private final boolean foodAvailable;
        private final boolean waterAvailable;
        private final boolean raining;
        private final boolean crowded;

        public Environment(boolean foodAvailable, boolean waterAvailable, boolean raining, boolean crowded) {
            this.foodAvailable = foodAvailable;
            this.waterAvailable = waterAvailable;
            this.raining = raining;
            this.crowded = crowded;
        }

        public boolean hasFood() {
            return foodAvailable;
        }

        public boolean hasWater() {
            return waterAvailable;
        }

        public boolean isRaining() {
            return raining;
        }

        public boolean isCrowded() {
            return crowded;
        }
    }

    /** Server-owned immutable state. The caller retains the returned state after each step. */
    public static final class State {

        private final LivestockWellness wellness;
        private final float food;
        private final float water;
        private final float freedom;
        private final int milk;
        private final int production;
        private final boolean child;

        public State(float food, float water, float freedom, int milk, int production, boolean child) {
            this(new LivestockWellness(food, water, freedom), food, water, freedom, milk, production, child);
        }

        private State(LivestockWellness wellness, float food, float water, float freedom, int milk, int production,
            boolean child) {
            this.wellness = Objects.requireNonNull(wellness, "wellness");
            if (production < 0) {
                throw new IllegalArgumentException("Production must be nonnegative");
            }
            this.food = food;
            this.water = water;
            this.freedom = freedom;
            this.milk = CowMilkRules.clampMilk(milk);
            this.production = production;
            this.child = child;
        }

        public LivestockWellness getWellness() {
            return wellness;
        }

        public float getFood() {
            return food;
        }

        public float getWater() {
            return water;
        }

        public float getFreedom() {
            return freedom;
        }

        public int getMilk() {
            return milk;
        }

        public int getProduction() {
            return production;
        }

        public boolean isChild() {
            return child;
        }
    }

    public static final class Result {

        private final State state;
        private final Outcome outcome;
        private final int randomDraw;

        private Result(State state, Outcome outcome, int randomDraw) {
            this.state = state;
            this.outcome = outcome;
            this.randomDraw = randomDraw;
        }

        public State getState() {
            return state;
        }

        public Outcome getOutcome() {
            return outcome;
        }

        /** Returns -1 when the caller did not enter the server cycle. */
        public int getRandomDraw() {
            return randomDraw;
        }
    }

    /**
     * Evaluates one caller-scheduled 100-tick phase. The caller supplies the phase through
     * {@code cycleDue}; this method does not derive it from a world clock.
     */
    public static Result step(State state, Environment environment, boolean serverSide, boolean cycleDue,
        RandomSource random) {
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(environment, "environment");
        if (!serverSide || !cycleDue) {
            return new Result(state, Outcome.NOT_SERVER_CYCLE, -1);
        }
        Objects.requireNonNull(random, "random");

        int draw = random.nextInt(CYCLE_GATE_BOUND);
        if (draw < 0 || draw >= CYCLE_GATE_BOUND) {
            throw new IllegalArgumentException("Cycle draw must be in [0, 10)");
        }
        if (draw == 0) {
            return new Result(state, Outcome.RANDOM_MISS, draw);
        }

        float food = adjust(state.getFood(), environment.hasFood());
        float water = adjustWater(state.getWater(), environment);
        float freedom = adjust(state.getFreedom(), !environment.isCrowded());
        LivestockWellness after = new LivestockWellness(food, water, freedom);

        int production = state.getProduction();
        if (after.isWell() && !state.isChild()) {
            if (production == Integer.MAX_VALUE) {
                throw new IllegalArgumentException("Production cannot be incremented");
            }
            production++;
        }

        CowMilkRules.Production settled = CowMilkRules.produceGoods(state.getMilk(), production);
        State next = new State(
            after,
            food,
            water,
            freedom,
            settled.getMilk(),
            settled.getRemainingProduction(),
            state.isChild());
        return new Result(next, Outcome.UPDATED, draw);
    }

    private static float adjust(float value, boolean positive) {
        float delta = positive ? POSITIVE_STEP : -NEGATIVE_STEP;
        return clamp(value + delta);
    }

    private static float adjustWater(float value, Environment environment) {
        if (environment.hasWater()) {
            return clamp(value + POSITIVE_STEP);
        }
        if (environment.isRaining()) {
            return clamp(value + .01f);
        }
        return clamp(value - NEGATIVE_STEP);
    }

    private static float clamp(float value) {
        return Math.max(0f, Math.min(1f, value));
    }
}
