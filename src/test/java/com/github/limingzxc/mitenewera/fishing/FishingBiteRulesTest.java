package com.github.limingzxc.mitenewera.fishing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

import com.github.limingzxc.mitenewera.fishing.FishingBiteRules.Facts;

/** ADV-021 after the water and reachability checks have already passed. */
public class FishingBiteRulesTest {

    @Test
    public void bothPeaksClampAtSixHundredAndTwentyFourHundredTicksOnEitherSide() {
        for (int peak : new int[] { 5500, 17500 }) {
            assertEquals(600, ordinaryAt(peak));
            for (int direction : new int[] { -1, 1 }) {
                assertEquals(600, ordinaryAt(peak + direction * 599));
                assertEquals(600, ordinaryAt(peak + direction * 600));
                assertEquals(601, ordinaryAt(peak + direction * 601));
                assertEquals(2399, ordinaryAt(peak + direction * 2399));
                assertEquals(2400, ordinaryAt(peak + direction * 2400));
                assertEquals(2400, ordinaryAt(peak + direction * 2401));
            }
        }
        assertEquals(2400, ordinaryAt(0));
        assertEquals(2400, ordinaryAt(11500));
        assertEquals(2400, ordinaryAt(23999));
    }

    @Test
    public void floatDivisionAndMultiplicationRoundBeforeTruncation() {
        // At distance 633 the single-precision product is 632.99994, unlike double or direct distance.
        assertEquals(632, ordinaryAt(4867));
        assertEquals(632, ordinaryAt(6133));
        assertEquals(632, ordinaryAt(16867));
        assertEquals(632, ordinaryAt(18133));
        assertEquals(633, ordinaryAt(6134));
        assertEquals(638, ordinaryAt(6138));
        // In double precision, the same round trip for 1206 would truncate to 1205.
        assertEquals(1206, ordinaryAt(6706));
        assertEquals(1265, ordinaryAt(18766));
    }

    @Test
    public void blueMoonReplacesOnlyTheBaseAndLightningHalvesIt() {
        assertEquals(2400, ordinaryAt(11500));
        assertEquals(600, FishingBiteRules.denominator(new Facts(11500, true, false, false, false, 0, false)));
        assertEquals(300, FishingBiteRules.denominator(new Facts(11500, true, true, false, false, 0, false)));
        assertEquals(1200, FishingBiteRules.denominator(new Facts(11500, false, true, false, false, 0, false)));
        assertEquals(302, FishingBiteRules.denominator(new Facts(6105, false, true, false, false, 0, false)));
    }

    @Test
    public void onlyEnabledSkillsWithoutFishingDoubleAfterTheWeatherTruncation() {
        assertEquals(302, FishingBiteRules.denominator(new Facts(6105, false, true, false, false, 0, false)));
        assertEquals(302, FishingBiteRules.denominator(new Facts(6105, false, true, false, true, 0, false)));
        assertEquals(302, FishingBiteRules.denominator(new Facts(6105, false, true, true, true, 0, false)));
        assertEquals(604, FishingBiteRules.denominator(new Facts(6105, false, true, true, false, 0, false)));
        assertEquals(4800, FishingBiteRules.denominator(new Facts(0, false, false, true, false, 0, false)));
    }

    @Test
    public void fortuneTruncatesAtEachLevelBeforeTheHotbarWorm() {
        assertEquals(543, FishingBiteRules.denominator(modified(1, false)));
        assertEquals(488, FishingBiteRules.denominator(modified(2, false)));
        assertEquals(439, FishingBiteRules.denominator(modified(3, false)));
        assertEquals(219, FishingBiteRules.denominator(modified(3, true)));
        assertEquals(302, FishingBiteRules.denominator(new Facts(6105, false, false, false, false, 0, true)));
        assertEquals(243, FishingBiteRules.denominator(new Facts(11500, true, true, true, false, 2, true)));
    }

    @Test
    public void invalidAdjustedTimeMissingFactsAndNegativeFortuneAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> ordinaryAt(-1));
        assertThrows(IllegalArgumentException.class, () -> ordinaryAt(24000));
        assertThrows(IllegalArgumentException.class, () -> modified(-1, false));
        assertThrows(IllegalArgumentException.class, () -> FishingBiteRules.denominator(null));
    }

    @Test
    public void zeroFromFortuneOrBaitIsRejectedWithoutInventingALevelCap() {
        Facts lastPositive = new Facts(5500, false, true, false, false, 37, false);
        assertEquals(1, FishingBiteRules.denominator(lastPositive));
        assertThrows(
            IllegalArgumentException.class,
            () -> FishingBiteRules.denominator(new Facts(5500, false, true, false, false, 38, false)));
        assertThrows(
            IllegalArgumentException.class,
            () -> FishingBiteRules.denominator(new Facts(5500, false, true, false, false, 37, true)));
    }

    @Test
    public void oneDrawWithTheFinalBoundAndOnlyZeroBites() {
        assertEveryDraw(modified(3, true), 219);
        assertEveryDraw(new Facts(11500, true, false, false, false, 0, false), 600);
        assertEveryDraw(new Facts(0, false, false, true, false, 0, false), 4800);
        assertEveryDraw(new Facts(5500, false, true, false, false, 37, false), 1);
    }

    private static void assertEveryDraw(Facts facts, int expectedBound) {
        for (int draw = 0; draw < expectedBound; draw++) {
            SingleDraw random = new SingleDraw(expectedBound, draw);
            assertEquals(draw == 0, FishingBiteRules.bites(facts, random));
            assertEquals(1, random.calls);
        }
    }

    @Test
    public void invalidInputsNeverReachTheRandomSource() {
        FishingBiteRules.RandomSource unexpected = bound -> {
            throw new AssertionError("Unexpected draw with bound " + bound);
        };
        assertThrows(IllegalArgumentException.class, () -> FishingBiteRules.bites(null, unexpected));
        assertThrows(IllegalArgumentException.class, () -> FishingBiteRules.bites(modified(3, true), null));
        assertThrows(
            IllegalArgumentException.class,
            () -> FishingBiteRules.bites(modified(Integer.MAX_VALUE, false), unexpected));
        Facts zeroAfterBait = new Facts(5500, false, true, false, false, 37, true);
        assertThrows(IllegalArgumentException.class, () -> FishingBiteRules.bites(zeroAfterBait, unexpected));
    }

    @Test
    public void outOfRangeDrawsAreRejectedWithoutRetrying() {
        for (int value : new int[] { -1, 219 }) {
            SingleDraw invalid = new SingleDraw(219, value);
            assertThrows(IllegalArgumentException.class, () -> FishingBiteRules.bites(modified(3, true), invalid));
            assertEquals(1, invalid.calls);
        }
    }

    private static int ordinaryAt(int adjustedTime) {
        return FishingBiteRules.denominator(new Facts(adjustedTime, false, false, false, false, 0, false));
    }

    /** Lightning above the water, skills enabled and Fishing missing. */
    private static Facts modified(int fortune, boolean rawWormInHotbar) {
        return new Facts(6105, false, true, true, false, fortune, rawWormInHotbar);
    }

    private static final class SingleDraw implements FishingBiteRules.RandomSource {

        private final int expectedBound;
        private final int value;
        private int calls;

        private SingleDraw(int expectedBound, int value) {
            this.expectedBound = expectedBound;
            this.value = value;
        }

        @Override
        public int nextInt(int bound) {
            assertEquals(expectedBound, bound);
            assertEquals(0, calls++);
            return value;
        }
    }
}
