package com.github.limingzxc.mitenewera.brewing;

import java.util.OptionalDouble;

/** ADV-007 for a single candidate already selected by the splash bounding box. */
public final class InstantSplashRules {

    private static final double RADIUS = 4.0;

    private final boolean blocksBadEffects;

    public InstantSplashRules(boolean playerThrower, boolean sameAsThrower, boolean witchThrower, boolean wolf,
        boolean witchAlly) {
        blocksBadEffects = (!playerThrower && sameAsThrower) || (witchThrower && wolf && witchAlly);
    }

    /**
     * Returns the factor to pass to one instant effect, or empty if the candidate is excluded.
     * A direct hit overrides only the attenuation. No duration threshold applies.
     *
     * @throws IllegalArgumentException if the squared distance is negative or non-finite
     */
    public OptionalDouble requestedFactor(boolean badEffect, double distanceSquared, boolean directHit) {
        if (!Double.isFinite(distanceSquared) || distanceSquared < 0.0) {
            throw new IllegalArgumentException("Squared distance must be finite and non-negative");
        }
        if (distanceSquared >= RADIUS * RADIUS || (badEffect && blocksBadEffects)) {
            return OptionalDouble.empty();
        }
        return OptionalDouble.of(directHit ? 1.0 : 1.0 - Math.sqrt(distanceSquared) / RADIUS);
    }
}
