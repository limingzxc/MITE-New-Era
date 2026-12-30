package com.github.limingzxc.mitenewera.player.effect;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.Optional;

import org.junit.Test;

import com.github.limingzxc.mitenewera.player.effect.SplashDurationRules.Result;

/** G02-04 / ADV-007. The first argument is the squared distance of an already selected candidate. */
public class SplashDurationRulesTest {

    @Test
    public void centerKeepsTheSuppliedDurationWithoutAHit() {
        assertResult(SplashDurationRules.calculate(0.0, false, 101), 1.0, 101, true);
    }

    @Test
    public void attenuationUsesLinearDistance() {
        assertResult(SplashDurationRules.calculate(2.25, false, 100), 0.625, 63, true);
    }

    @Test
    public void directHitOverridesAttenuation() {
        assertResult(SplashDurationRules.calculate(9.0, false, 100), 0.25, 25, true);
        assertResult(SplashDurationRules.calculate(9.0, true, 100), 1.0, 100, true);
    }

    @Test
    public void rangeCutoffExcludesEvenDirectHits() {
        for (double squared : new double[] { 16.0, Math.nextUp(16.0), 25.0 }) {
            assertEquals(Optional.empty(), SplashDurationRules.calculate(squared, false, 100));
            assertEquals(Optional.empty(), SplashDurationRules.calculate(squared, true, 100));
        }
    }

    @Test
    public void justInsideRangeStillReturnsARoundedDuration() {
        double squared = Math.nextDown(16.0);
        Result result = SplashDurationRules.calculate(squared, false, 21)
            .get();
        assertTrue(result.getFactor() > 0.0);
        assertEquals(0, result.getDurationTicks());
        assertFalse(result.passesDurationThreshold());
        assertResult(SplashDurationRules.calculate(squared, true, 21), 1.0, 21, true);
    }

    @Test
    public void thresholdUsesRoundedTicksIncludingHalfTicks() {
        assertResult(SplashDurationRules.calculate(9.0, false, 81), 0.25, 20, false);
        assertResult(SplashDurationRules.calculate(9.0, false, 82), 0.25, 21, true);
    }

    @Test
    public void directHitsStillRequireMoreThanTwentyTicks() {
        assertResult(SplashDurationRules.calculate(9.0, true, 0), 1.0, 0, false);
        assertResult(SplashDurationRules.calculate(9.0, true, 20), 1.0, 20, false);
        assertResult(SplashDurationRules.calculate(9.0, true, 21), 1.0, 21, true);
    }

    @Test
    public void fractionsOnEitherSideOfHalfRoundInOppositeDirections() {
        assertResult(SplashDurationRules.calculate(9.0, false, 101), 0.25, 25, true);
        assertResult(SplashDurationRules.calculate(9.0, false, 103), 0.25, 26, true);
    }

    @Test
    public void invalidSquaredDistancesAreRejectedBeforeHitHandling() {
        double[] invalid = { -1.0, Double.NaN, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY };
        for (double squared : invalid) {
            assertThrows(IllegalArgumentException.class, () -> SplashDurationRules.calculate(squared, false, 100));
            assertThrows(IllegalArgumentException.class, () -> SplashDurationRules.calculate(squared, true, 100));
        }
    }

    private static void assertResult(Optional<Result> calculation, double factor, int ticks, boolean passes) {
        assertTrue(calculation.isPresent());
        Result result = calculation.get();
        assertEquals(factor, result.getFactor(), 0.0);
        assertEquals(ticks, result.getDurationTicks());
        assertEquals(passes, result.passesDurationThreshold());
    }
}
