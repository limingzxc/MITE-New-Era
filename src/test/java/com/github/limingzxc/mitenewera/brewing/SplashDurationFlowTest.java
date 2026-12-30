package com.github.limingzxc.mitenewera.brewing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.github.limingzxc.mitenewera.player.effect.SplashDurationRules;

/** G02-09. Each test enters at the composed flow with one already-qualified candidate. */
public class SplashDurationFlowTest {

    @Test
    public void calculatesSplashBaseDurationExactlyOnceAtTheCenter() {
        SplashDurationRules.Result result = SplashDurationFlow.calculate(1, 0, 1.0, 0.0, false)
            .get();

        assertEquals(2701, result.getDurationTicks());
        assertEquals(1.0, result.getFactor(), 0.0);
        assertTrue(result.passesDurationThreshold());
    }

    @Test
    public void reducesSplashDurationAfterApplyingTheSplashConversion() {
        SplashDurationRules.Result result = SplashDurationFlow.calculate(1, 9, 6.0 / 7.0, 9.0, false)
            .get();

        // 7 -> 6 -> 5 -> 1. Attenuating before the splash conversion would produce 2.
        assertEquals(1, result.getDurationTicks());
        assertEquals(0.25, result.getFactor(), 0.0);
    }

    @Test
    public void directHitKeepsFullSplashConvertedDurationInRange() {
        SplashDurationRules.Result result = SplashDurationFlow.calculate(2, 1, 0.5, 9.0, true)
            .get();

        assertEquals(1801, result.getDurationTicks());
        assertEquals(1.0, result.getFactor(), 0.0);
        assertTrue(result.passesDurationThreshold());
    }

    @Test
    public void squaredDistanceSixteenIsOutsideForDirectAndIndirectHits() {
        assertFalse(
            SplashDurationFlow.calculate(1, 0, 1.0, 16.0, false)
                .isPresent());
        assertFalse(
            SplashDurationFlow.calculate(1, 0, 1.0, 16.0, true)
                .isPresent());
        assertTrue(
            SplashDurationFlow.calculate(1, 0, 1.0, Math.nextDown(16.0), false)
                .isPresent());
        assertTrue(
            SplashDurationFlow.calculate(1, 0, 1.0, Math.nextDown(16.0), true)
                .isPresent());
    }

    @Test
    public void roundsAfterBothConversionsBeforeApplyingTheThreshold() {
        SplashDurationRules.Result twenty = SplashDurationFlow.calculate(1, 5, 61.0 / 64.0, 9.0, false)
            .get();
        SplashDurationRules.Result twentyOne = SplashDurationFlow.calculate(1, 5, 55.0 / 56.0, 9.0, false)
            .get();

        assertEquals(20, twenty.getDurationTicks());
        assertEquals(0.25, twenty.getFactor(), 0.0);
        assertFalse(twenty.passesDurationThreshold());
        assertEquals(21, twentyOne.getDurationTicks());
        assertTrue(twentyOne.passesDurationThreshold());
    }

    @Test
    public void directHitStillUsesRoundedTicksForTheThreshold() {
        SplashDurationRules.Result twenty = SplashDurationFlow.calculate(1, 7, 15.0 / 16.0, 9.0, true)
            .get();
        SplashDurationRules.Result twentyOne = SplashDurationFlow.calculate(1, 7, 31.0 / 32.0, 9.0, true)
            .get();

        assertEquals(20, twenty.getDurationTicks());
        assertFalse(twenty.passesDurationThreshold());
        assertEquals(21, twentyOne.getDurationTicks());
        assertTrue(twentyOne.passesDurationThreshold());
    }

    @Test
    public void rejectsUnqualifiedOrInvalidCandidatesBeforeReturningATargetResult() {
        assertThrows(IllegalArgumentException.class, () -> SplashDurationFlow.calculate(0, 0, 1.0, 16.0, false));
        assertThrows(IllegalArgumentException.class, () -> SplashDurationFlow.calculate(1, 0, 1.0, Double.NaN, true));
    }
}
