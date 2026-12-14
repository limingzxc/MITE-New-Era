package com.github.limingzxc.mitenewera.brewing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

/** G02-06 / ADV-006. Inputs exercise the arithmetic without claiming a reachable recipe. */
public class PotionDurationRulesTest {

    @Test
    public void requiresAPositiveResultEvenForInstantEffects() {
        assertThrows(IllegalArgumentException.class, () -> PotionDurationRules.rawTicks(0, true, 0, 1.0, 0));
        assertThrows(IllegalArgumentException.class, () -> PotionDurationRules.rawTicks(-1, false, 0, 1.0, 0));
    }

    @Test
    public void instantEffectsBypassScalingAndSplash() {
        assertEquals(1, PotionDurationRules.rawTicks(1, true, 0, 1.0, 0));
        assertEquals(1, PotionDurationRules.rawTicks(2, true, 2, 0.25, 0x4000));
        assertEquals(1, PotionDurationRules.rawTicks(1, true, -1, Double.NaN, 0x4000));
    }

    @Test
    public void baseDurationDependsOnBothTermsOfThePositiveResult() {
        assertEquals(3600, PotionDurationRules.rawTicks(1, false, 0, 1.0, 0));
        assertEquals(9600, PotionDurationRules.rawTicks(2, false, 0, 1.0, 0));
        assertEquals(15600, PotionDurationRules.rawTicks(3, false, 0, 1.0, 0));
    }

    @Test
    public void discardsShiftRemainderBeforeApplyingEffectiveness() {
        assertEquals(4800, PotionDurationRules.rawTicks(2, false, 1, 1.0, 0));
        // 3600 >> 5 is 112. Scaling the untruncated 112.5 would round to 169.
        assertEquals(168, PotionDurationRules.rawTicks(1, false, 5, 1.5, 0));
    }

    @Test
    public void roundsHalfUpAfterScaling() {
        assertEquals(113, PotionDurationRules.rawTicks(1, false, 4, 0.5, 0));
        // 3600 >> 11 is exactly one tick.
        assertEquals(0, PotionDurationRules.rawTicks(1, false, 11, Math.nextDown(0.5), 0));
        assertEquals(1, PotionDurationRules.rawTicks(1, false, 11, 0.5, 0));
        assertEquals(1, PotionDurationRules.rawTicks(1, false, 11, Math.nextUp(0.5), 0));
    }

    @Test
    public void onlyTheSplashBitSelectsTheSecondRoundingStep() {
        assertEquals(3600, PotionDurationRules.rawTicks(1, false, 0, 1.0, 0xBFFF));
        assertEquals(2701, PotionDurationRules.rawTicks(1, false, 0, 1.0, 0x4000));
        assertEquals(2701, PotionDurationRules.rawTicks(1, false, 0, 1.0, 0xFFFF));
    }

    @Test
    public void splashUsesTheAlreadyRoundedInteger() {
        // 112 / 32 = 3.5 -> 4 -> round(3.5) = 4. Combining both scales would give 3.
        assertEquals(4, PotionDurationRules.rawTicks(1, false, 5, 1.0 / 32, 0x4000));
    }

    @Test
    public void splashRoundsAllFourQuarterRemaindersIncludingZero() {
        int[] expected = { 1, 1, 2, 3, 4, 4, 5, 6 };
        for (int ticks = 0; ticks < expected.length; ticks++) {
            assertEquals(ticks, PotionDurationRules.rawTicks(1, false, 11, ticks, 0));
            assertEquals(expected[ticks], PotionDurationRules.rawTicks(1, false, 11, ticks, 0x4000));
        }
    }

    @Test
    public void shiftingAwayTheLastBitLeavesZeroBeforeSplash() {
        assertEquals(0, PotionDurationRules.rawTicks(1, false, 12, 2.0, 0));
        assertEquals(1, PotionDurationRules.rawTicks(1, false, 12, 2.0, 0x4000));
    }

    @Test
    public void rejectsInvalidScalingInputsForTimedEffects() {
        assertThrows(IllegalArgumentException.class, () -> PotionDurationRules.rawTicks(1, false, -1, 1.0, 0));
        for (double factor : new double[] { -0.1, Double.NaN, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY }) {
            assertThrows(IllegalArgumentException.class, () -> PotionDurationRules.rawTicks(1, false, 0, factor, 0));
        }
    }

    @Test
    public void wideBaseAndLargeShiftsDoNotWrap() {
        assertEquals(2999, PotionDurationRules.rawTicks(Integer.MAX_VALUE, false, 32, 1.0, 0));
        assertEquals(1, PotionDurationRules.rawTicks(Integer.MAX_VALUE, false, 43, 1.0, 0));
        assertEquals(0, PotionDurationRules.rawTicks(Integer.MAX_VALUE, false, 44, 1.0, 0));
        assertEquals(0, PotionDurationRules.rawTicks(1, false, 64, 1.0, 0));
        assertEquals(0, PotionDurationRules.rawTicks(1, false, Integer.MAX_VALUE, 1.0, 0));
    }

    @Test
    public void checksIntRangeOnlyAfterTheLastRoundingStep() {
        double aboveMax = Integer.MAX_VALUE + 1.0;
        assertEquals(Integer.MAX_VALUE, PotionDurationRules.rawTicks(1, false, 11, Integer.MAX_VALUE, 0));
        assertThrows(ArithmeticException.class, () -> PotionDurationRules.rawTicks(1, false, 11, aboveMax, 0));
        assertEquals(1610612737, PotionDurationRules.rawTicks(1, false, 11, aboveMax, 0x4000));
        assertThrows(
            ArithmeticException.class,
            () -> PotionDurationRules.rawTicks(1, false, 0, Double.MAX_VALUE, 0x4000));
    }
}
