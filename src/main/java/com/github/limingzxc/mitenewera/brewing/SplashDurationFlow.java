package com.github.limingzxc.mitenewera.brewing;

import java.util.Optional;

import com.github.limingzxc.mitenewera.player.effect.SplashDurationRules;
import com.github.limingzxc.mitenewera.player.effect.SplashDurationRules.Result;

/** Composes ADV-006 and ADV-007 for one already-qualified, non-instant splash candidate. */
public final class SplashDurationFlow {

    private SplashDurationFlow() {}

    /**
     * Converts the timed effect to splash duration once, then applies the candidate distance rule.
     *
     * @param positiveMatch   positive effect-match value for the selected candidate
     * @param amplifier       effect amplifier
     * @param effectiveness   timed-effect factor
     * @param distanceSquared squared distance from the splash source
     * @param directHit       whether the candidate was hit directly
     * @return empty when the candidate is outside the splash radius
     */
    public static Optional<Result> calculate(int positiveMatch, int amplifier, double effectiveness,
        double distanceSquared, boolean directHit) {
        int splashTicks = PotionDurationRules.rawTicks(positiveMatch, false, amplifier, effectiveness, 0x4000);
        return SplashDurationRules.calculate(distanceSquared, directHit, splashTicks);
    }
}
