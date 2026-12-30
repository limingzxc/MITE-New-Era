package com.github.limingzxc.mitenewera.livestock;

import java.util.OptionalInt;
import java.util.function.IntUnaryOperator;

import com.github.limingzxc.mitenewera.livestock.LivestockWellnessCycle.Environment;

/** ADV-016 and ADV-019 for one due server-side sheep checkpoint. Grazing is a separate event. */
public final class SheepWellnessCycleRules {

    private SheepWellnessCycleRules() {}

    public static Result step(LivestockWellness before, int production, boolean child, Environment environment,
        IntUnaryOperator nextInt) {
        LivestockWellnessCycle cycle = LivestockWellnessCycle.step(before, production, child, environment, nextInt);
        if (cycle.draw == 0) {
            return new Result(cycle, OptionalInt.empty(), cycle.production);
        }

        int remaining = SheepProduceRules.produceGoods(cycle.production);
        return new Result(cycle, OptionalInt.of(cycle.production), remaining);
    }

    /** Only wellness and remaining production carry over to the next checkpoint. */
    public static final class Result {

        private final LivestockWellness wellness;
        private final int randomDraw;
        private final OptionalInt checkedProduction;
        private final int remainingProduction;

        private Result(LivestockWellnessCycle cycle, OptionalInt checkedProduction, int remainingProduction) {
            this.wellness = cycle.wellness;
            this.randomDraw = cycle.draw;
            this.checkedProduction = checkedProduction;
            this.remainingProduction = remainingProduction;
        }

        public LivestockWellness getWellness() {
            return wellness;
        }

        public int getRandomDraw() {
            return randomDraw;
        }

        /** Counter after any gain and before clearing. Empty only when the gate missed. */
        public OptionalInt getCheckedProduction() {
            return checkedProduction;
        }

        public int getRemainingProduction() {
            return remainingProduction;
        }
    }
}
