package com.github.limingzxc.mitenewera.livestock;

import com.github.limingzxc.mitenewera.livestock.ChickenProduceRules.Decision;
import com.github.limingzxc.mitenewera.livestock.ChickenProduceRules.Outcome;
import com.github.limingzxc.mitenewera.livestock.ChickenProduceRules.RandomSource;
import com.github.limingzxc.mitenewera.livestock.LivestockWellnessCycle.Environment;

/** ADV-016 and ADV-019 for one already due server-side chicken checkpoint. */
public final class ChickenWellnessCycleRules {

    private ChickenWellnessCycleRules() {}

    public static Result step(LivestockWellness before, int production, boolean child, Environment environment,
        boolean featherInventoryFull, RandomSource random) {
        LivestockWellnessCycle cycle = LivestockWellnessCycle
            .step(before, production, child, environment, random::nextInt);
        if (cycle.draw == 0) {
            return new Result(cycle, Outcome.NONE, production);
        }

        Decision goods = ChickenProduceRules.evaluate(cycle.production, featherInventoryFull, random);
        return new Result(cycle, goods.getOutcome(), goods.getRemainingProduction());
    }

    /** The caller retains wellness and remaining production. The outcome only requests an item. */
    public static final class Result {

        private final LivestockWellness wellness;
        private final int randomDraw;
        private final Outcome outcome;
        private final int remainingProduction;

        private Result(LivestockWellnessCycle cycle, Outcome outcome, int remainingProduction) {
            this.wellness = cycle.wellness;
            this.randomDraw = cycle.draw;
            this.outcome = outcome;
            this.remainingProduction = remainingProduction;
        }

        public LivestockWellness getWellness() {
            return wellness;
        }

        public int getRandomDraw() {
            return randomDraw;
        }

        public Outcome getOutcome() {
            return outcome;
        }

        public int getRemainingProduction() {
            return remainingProduction;
        }
    }
}
