package com.github.limingzxc.mitenewera.world.spawn;

import static org.junit.Assert.assertEquals;

import org.junit.Test;
import org.junit.runner.JUnitCore;

import com.github.limingzxc.mitenewera.world.spawn.RevenantCandidateHeightRules.Result;
import com.github.limingzxc.mitenewera.world.time.WorldClockSnapshot;

/** F03-15 / WORLD-001..003 and WORLD-010. Times are raw ages in ticks. */
public class RevenantCandidateHeightRulesTest {

    private static final long ORDINARY_DAY = 7L * 24000L;
    private static final long BLOOD_DAY = 31L * 24000L;
    private static final long BLOOD_NIGHT = BLOOD_DAY + 18000L;

    /** Entry point for the standalone Java 8 review fixture. */
    public static void main(String[] args) {
        JUnitCore.main(RevenantCandidateHeightRulesTest.class.getName());
    }

    @Test
    public void belowAndAtLimitAlwaysPassInTheOverworld() {
        for (long age : new long[] { ORDINARY_DAY, ORDINARY_DAY + 18000L, BLOOD_DAY, BLOOD_NIGHT }) {
            assertHeight(age, 43, Result.ELIGIBLE);
            assertHeight(age, 44, Result.ELIGIBLE);
        }
    }

    @Test
    public void ordinaryDayAndFullMoonNightRejectAboveLimit() {
        assertHeight(ORDINARY_DAY, 45, Result.REJECTED);
        assertHeight(ORDINARY_DAY + 18000L, 45, Result.REJECTED);
    }

    @Test
    public void bloodMoonDaytimeDoesNotLiftTheLimit() {
        assertHeight(BLOOD_DAY, 45, Result.REJECTED);
    }

    @Test
    public void bloodMoonNightLiftsTheLimit() {
        assertHeight(BLOOD_NIGHT, 45, Result.ELIGIBLE);
        assertHeight(BLOOD_NIGHT, 64, Result.ELIGIBLE);
    }

    @Test
    public void bloodMoonNightIncludesBothDaylightEndpoints() {
        assertHeight(BLOOD_DAY + 12999L, 45, Result.REJECTED);
        assertHeight(BLOOD_DAY + 13000L, 45, Result.ELIGIBLE);
        assertHeight(BLOOD_DAY + 23000L, 45, Result.ELIGIBLE);
        assertHeight(BLOOD_DAY + 23001L, 45, Result.REJECTED);
    }

    @Test
    public void blueMoonNightDoesNotLiftTheLimit() {
        assertHeight(127L * 24000L + 18000L, 45, Result.REJECTED);
    }

    @Test
    public void vanillaDaylightTimeCannotGrantOrCancelTheException() {
        WorldClockSnapshot day = new WorldClockSnapshot(BLOOD_DAY, BLOOD_NIGHT, 0);
        WorldClockSnapshot night = new WorldClockSnapshot(BLOOD_NIGHT, BLOOD_DAY, 0);

        assertEquals(Result.REJECTED, RevenantCandidateHeightRules.evaluate(day, 45));
        assertEquals(Result.ELIGIBLE, RevenantCandidateHeightRules.evaluate(night, 45));
    }

    @Test
    public void otherDimensionsAreNotApplicableOnEitherSideOfTheLimit() {
        for (int dimension : new int[] { -2, -1, 1, 7 }) {
            WorldClockSnapshot other = new WorldClockSnapshot(BLOOD_NIGHT, BLOOD_NIGHT, dimension);
            assertEquals(Result.NOT_APPLICABLE, RevenantCandidateHeightRules.evaluate(other, 44));
            assertEquals(Result.NOT_APPLICABLE, RevenantCandidateHeightRules.evaluate(other, 45));
        }
    }

    @Test(expected = NullPointerException.class)
    public void missingSnapshotIsRejectedEvenAtTheLimit() {
        RevenantCandidateHeightRules.evaluate(null, 44);
    }

    private static void assertHeight(long age, int y, Result expected) {
        WorldClockSnapshot clock = new WorldClockSnapshot(age, age, 0);
        assertEquals("age=" + age + ", y=" + y, expected, RevenantCandidateHeightRules.evaluate(clock, y));
    }
}
