package com.github.limingzxc.mitenewera.livestock;

import java.util.Objects;

/** G03-16: one caller-scheduled, server-side cow wellness and production cycle. */
public final class CowWellnessCycleRules {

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

        private final LivestockWellnessCycle.Environment facts;

        public Environment(boolean foodAvailable, boolean waterAvailable, boolean raining, boolean crowded) {
            this.facts = new LivestockWellnessCycle.Environment(foodAvailable, waterAvailable, raining, crowded);
        }

        public boolean hasFood() {
            return facts.foodAvailable;
        }

        public boolean hasWater() {
            return facts.waterAvailable;
        }

        public boolean isRaining() {
            return facts.raining;
        }

        public boolean isCrowded() {
            return facts.crowded;
        }
    }

    /** Server-owned immutable state. The caller retains the returned state after each step. */
    public static final class State {

        private final LivestockWellness wellness;
        private final int milk;
        private final int production;
        private final boolean child;

        public State(float food, float water, float freedom, int milk, int production, boolean child) {
            this(new LivestockWellness(food, water, freedom), milk, production, child);
        }

        private State(LivestockWellness wellness, int milk, int production, boolean child) {
            this.wellness = Objects.requireNonNull(wellness, "wellness");
            if (production < 0) {
                throw new IllegalArgumentException("Production must be nonnegative");
            }
            this.milk = CowMilkRules.clampMilk(milk);
            this.production = production;
            this.child = child;
        }

        public LivestockWellness getWellness() {
            return wellness;
        }

        public float getFood() {
            return wellness.getFood();
        }

        public float getWater() {
            return wellness.getWater();
        }

        public float getFreedom() {
            return wellness.getFreedom();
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

        LivestockWellnessCycle cycle = LivestockWellnessCycle
            .step(state.getWellness(), state.getProduction(), state.isChild(), environment.facts, random::nextInt);
        if (cycle.draw == 0) {
            return new Result(state, Outcome.RANDOM_MISS, cycle.draw);
        }

        CowMilkRules.Production settled = CowMilkRules.produceGoods(state.getMilk(), cycle.production);
        State next = new State(
            cycle.wellness,
            settled.getMilk(),
            settled.getRemainingProduction(),
            state.isChild());
        return new Result(next, Outcome.UPDATED, cycle.draw);
    }
}
