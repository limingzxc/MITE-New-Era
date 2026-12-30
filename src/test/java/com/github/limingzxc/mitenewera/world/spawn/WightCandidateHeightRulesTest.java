package com.github.limingzxc.mitenewera.world.spawn;

import static org.junit.Assert.assertEquals;

import org.junit.Test;
import org.junit.runner.JUnitCore;

import com.github.limingzxc.mitenewera.world.spawn.WightCandidateHeightRules.Result;
import com.github.limingzxc.mitenewera.world.time.WorldClockSnapshot;

/** F03-13 / WORLD-001..003 and WORLD-010. Times are raw ages in ticks. */
public class WightCandidateHeightRulesTest {

    private static final long ORDINARY_DAY = 7L * 24000L;
    private static final long BLOOD_DAY = 31L * 24000L;
    private static final long BLOOD_NIGHT = BLOOD_DAY + 18000L;

    /** Entry point for the standalone Java 8 review fixture. */
    public static void main(String[] args) {
        JUnitCore.main(WightCandidateHeightRulesTest.class.getName());
    }

    @Test
    public void belowAndAtLimitAlwaysPassInTheOverworld() {
        for (long age : new long[] { ORDINARY_DAY, ORDINARY_DAY + 18000L, BLOOD_DAY, BLOOD_NIGHT }) {
            WorldClockSnapshot clock = overworld(age);
            assertEquals(Result.ELIGIBLE, WightCandidateHeightRules.evaluate(clock, 47, false));
            assertEquals(Result.ELIGIBLE, WightCandidateHeightRules.evaluate(clock, 48, false));
            assertEquals(Result.ELIGIBLE, WightCandidateHeightRules.evaluate(clock, 48, true));
        }
    }

    @Test
    public void ordinaryDayAndFullMoonNightRejectBothBiomesAboveLimit() {
        assertBothRejectedAt49(ORDINARY_DAY);
        assertBothRejectedAt49(ORDINARY_DAY + 18000L);
    }

    @Test
    public void bloodMoonDaytimeRejectsBothBiomesAboveLimit() {
        assertBothRejectedAt49(BLOOD_DAY);
    }

    @Test
    public void bloodMoonNightOnlyLiftsTheLimitInFrozenBiomes() {
        WorldClockSnapshot night = overworld(BLOOD_NIGHT);
        for (int y : new int[] { 49, 64 }) {
            assertEquals(Result.REJECTED, WightCandidateHeightRules.evaluate(night, y, false));
            assertEquals(Result.ELIGIBLE, WightCandidateHeightRules.evaluate(night, y, true));
        }
    }

    @Test
    public void frozenBiomeUsesBothStrictDaylightBoundaries() {
        assertFrozenAt49(BLOOD_DAY + 12999L, Result.REJECTED);
        assertFrozenAt49(BLOOD_DAY + 13000L, Result.ELIGIBLE);
        assertFrozenAt49(BLOOD_DAY + 23000L, Result.ELIGIBLE);
        assertFrozenAt49(BLOOD_DAY + 23001L, Result.REJECTED);
    }

    @Test
    public void blueMoonNightDoesNotLiftTheLimit() {
        assertBothRejectedAt49(127L * 24000L + 18000L);
    }

    @Test
    public void vanillaDaylightTimeCannotGrantOrCancelTheException() {
        WorldClockSnapshot day = new WorldClockSnapshot(BLOOD_DAY, BLOOD_NIGHT, 0);
        WorldClockSnapshot night = new WorldClockSnapshot(BLOOD_NIGHT, BLOOD_DAY, 0);

        assertEquals(Result.REJECTED, WightCandidateHeightRules.evaluate(day, 49, true));
        assertEquals(Result.ELIGIBLE, WightCandidateHeightRules.evaluate(night, 49, true));
    }

    @Test
    public void otherDimensionsAreNotApplicableOnEitherSideOfTheLimit() {
        for (int dimension : new int[] { -2, -1, 1, 7 }) {
            WorldClockSnapshot other = new WorldClockSnapshot(BLOOD_NIGHT, 0L, dimension);
            assertEquals(Result.NOT_APPLICABLE, WightCandidateHeightRules.evaluate(other, 48, false));
            assertEquals(Result.NOT_APPLICABLE, WightCandidateHeightRules.evaluate(other, 49, true));
        }
    }

    @Test(expected = NullPointerException.class)
    public void missingSnapshotIsRejectedEvenAtTheLimit() {
        WightCandidateHeightRules.evaluate(null, 48, false);
    }

    private static WorldClockSnapshot overworld(long age) {
        return new WorldClockSnapshot(age, age, 0);
    }

    private static void assertBothRejectedAt49(long age) {
        WorldClockSnapshot clock = overworld(age);
        assertEquals(Result.REJECTED, WightCandidateHeightRules.evaluate(clock, 49, false));
        assertEquals(Result.REJECTED, WightCandidateHeightRules.evaluate(clock, 49, true));
    }

    private static void assertFrozenAt49(long age, Result expected) {
        assertEquals(expected, WightCandidateHeightRules.evaluate(overworld(age), 49, true));
    }
}
