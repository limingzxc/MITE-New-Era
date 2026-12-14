package com.github.limingzxc.mitenewera.player.effect;

import java.util.Optional;

/** ADV-007 duration calculation for one non-instant effect on an existing splash candidate. */
public final class SplashDurationRules {

    private static final double RADIUS = 4.0;

    private SplashDurationRules() {}

    /**
     * The supplied duration already includes any preparation modifiers. Only out-of-range candidates
     * yield an empty result. In-range results retain the rounded duration even below the application threshold.
     *
     * @throws IllegalArgumentException if the squared distance is negative or non-finite
     */
    public static Optional<Result> calculate(double distanceSquared, boolean directHit, int durationTicks) {
        if (!Double.isFinite(distanceSquared) || distanceSquared < 0.0) {
            throw new IllegalArgumentException("Squared distance must be finite and non-negative");
        }
        if (distanceSquared >= RADIUS * RADIUS) {
            return Optional.empty();
        }

        double factor = directHit ? 1.0 : 1.0 - Math.sqrt(distanceSquared) / RADIUS;
        int roundedTicks = (int) (factor * durationTicks + 0.5);
        return Optional.of(new Result(factor, roundedTicks));
    }

    public static final class Result {

        private final double factor;
        private final int durationTicks;

        private Result(double factor, int durationTicks) {
            this.factor = factor;
            this.durationTicks = durationTicks;
        }

        public double getFactor() {
            return factor;
        }

        public int getDurationTicks() {
            return durationTicks;
        }

        public boolean passesDurationThreshold() {
            return durationTicks > 20;
        }
    }
}
