package com.github.limingzxc.mitenewera.brewing;

import java.util.Optional;

import com.github.limingzxc.mitenewera.player.effect.SplashDurationRules.Result;

/** ADV-007 for one splash candidate. The caller supplies all thrower and target facts. */
public final class SplashCandidate {

    private final boolean blocksBadEffects;

    public SplashCandidate(boolean playerThrower, boolean sameAsThrower, boolean witchThrower, boolean wolf,
        boolean witchAlly) {
        blocksBadEffects = (!playerThrower && sameAsThrower) || (witchThrower && wolf && witchAlly);
    }

    /** Returns the eligible timed effect without applying it or prescribing host evaluation order. */
    public Optional<Result> applicableDuration(boolean badEffect, int positiveMatch, int amplifier, double effectiveness,
        double distanceSquared, boolean directHit) {
        Optional<Result> duration = SplashDurationFlow.calculate(
            positiveMatch,
            amplifier,
            effectiveness,
            distanceSquared,
            directHit);
        if (badEffect && blocksBadEffects) {
            return Optional.empty();
        }
        return duration.filter(Result::passesDurationThreshold);
    }
}
