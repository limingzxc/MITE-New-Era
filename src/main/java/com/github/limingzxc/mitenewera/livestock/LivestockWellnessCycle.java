package com.github.limingzxc.mitenewera.livestock;

import java.util.Objects;
import java.util.function.IntUnaryOperator;

/** ADV-016 at a due server checkpoint, before the species-specific production check. */
public final class LivestockWellnessCycle {

    private static final int CYCLE_GATE_BOUND = 10;
    private static final float POSITIVE_STEP = .1f;
    private static final float NEGATIVE_STEP = .005f;

    /** The caller resolves nearby food, usable water, rain and crowding. */
    public static final class Environment {

        final boolean foodAvailable;
        final boolean waterAvailable;
        final boolean raining;
        final boolean crowded;

        public Environment(boolean foodAvailable, boolean waterAvailable, boolean raining, boolean crowded) {
            this.foodAvailable = foodAvailable;
            this.waterAvailable = waterAvailable;
            this.raining = raining;
            this.crowded = crowded;
        }
    }

    final int draw;
    final LivestockWellness wellness;
    final int production;

    private LivestockWellnessCycle(int draw, LivestockWellness wellness, int production) {
        this.draw = draw;
        this.wellness = wellness;
        this.production = production;
    }

    static LivestockWellnessCycle step(LivestockWellness before, int production, boolean child, Environment environment,
        IntUnaryOperator nextInt) {
        Objects.requireNonNull(before, "wellness");
        Objects.requireNonNull(environment, "environment");
        if (production < 0) {
            throw new IllegalArgumentException("Production must be nonnegative");
        }
        int draw = nextInt.applyAsInt(CYCLE_GATE_BOUND);
        if (draw < 0 || draw >= CYCLE_GATE_BOUND) {
            throw new IllegalArgumentException("Cycle draw must be in [0, 10)");
        }
        if (draw == 0) {
            return new LivestockWellnessCycle(draw, before, production);
        }

        LivestockWellness after = new LivestockWellness(
            adjust(before.getFood(), environment.foodAvailable),
            adjustWater(before.getWater(), environment),
            adjust(before.getFreedom(), !environment.crowded));
        if (after.isWell() && !child) {
            if (production == Integer.MAX_VALUE) {
                throw new IllegalArgumentException("Production cannot be incremented");
            }
            production++;
        }
        return new LivestockWellnessCycle(draw, after, production);
    }

    private static float adjust(float value, boolean positive) {
        float delta = positive ? POSITIVE_STEP : -NEGATIVE_STEP;
        return clamp(value + delta);
    }

    private static float adjustWater(float value, Environment environment) {
        if (environment.waterAvailable) {
            return clamp(value + POSITIVE_STEP);
        }
        if (environment.raining) {
            return clamp(value + .01f);
        }
        return clamp(value - NEGATIVE_STEP);
    }

    private static float clamp(float value) {
        return Math.max(0f, Math.min(1f, value));
    }
}
