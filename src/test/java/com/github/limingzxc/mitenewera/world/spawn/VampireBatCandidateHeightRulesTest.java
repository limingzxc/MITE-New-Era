package com.github.limingzxc.mitenewera.world.spawn;

import static org.junit.Assert.assertEquals;

import org.junit.Test;
import org.junit.runner.JUnitCore;

import com.github.limingzxc.mitenewera.world.spawn.VampireBatCandidateHeightRules.Result;
import com.github.limingzxc.mitenewera.world.time.WorldClockSnapshot;

/** F03-16 / WORLD-010. All ages are unadjusted ticks. */
public class VampireBatCandidateHeightRulesTest {

    private static final long ORDINARY_DAY = 7L * 24000L;
    private static final long BLOOD_DAY = 31L * 24000L;
    private static final long BLOOD_NIGHT = BLOOD_DAY + 18000L;

    /** Entry point for the standalone Java 8 review fixture. */
    public static void main(String[] args) {
        JUnitCore.main(VampireBatCandidateHeightRulesTest.class.getName());
    }

    @Test
    public void ordinaryDayAndFullMoonNightIncludeTheLimit() {
        for (long age : new long[] { ORDINARY_DAY, ORDINARY_DAY + 18000L }) {
            assertHeight(age, 47, Result.ELIGIBLE);
            assertHeight(age, 48, Result.ELIGIBLE);
            assertHeight(age, 49, Result.REJECTED);
        }
    }

    @Test
    public void bloodMoonDaytimeKeepsTheLimit() {
        assertHeight(BLOOD_DAY, 48, Result.ELIGIBLE);
        assertHeight(BLOOD_DAY, 49, Result.REJECTED);
        assertHeight(BLOOD_DAY, 64, Result.REJECTED);
    }

    @Test
    public void bloodMoonNightLiftsTheLimit() {
        assertHeight(BLOOD_NIGHT, 48, Result.ELIGIBLE);
        assertHeight(BLOOD_NIGHT, 49, Result.ELIGIBLE);
        assertHeight(BLOOD_NIGHT, 64, Result.ELIGIBLE);
    }

    @Test
    public void exceptionStartsAndEndsAtTheNightBoundaries() {
        assertHeight(BLOOD_DAY + 12999L, 49, Result.REJECTED);
        assertHeight(BLOOD_DAY + 13000L, 49, Result.ELIGIBLE);
        assertHeight(BLOOD_DAY + 23000L, 49, Result.ELIGIBLE);
        assertHeight(BLOOD_DAY + 23001L, 49, Result.REJECTED);
    }

    @Test
    public void blueMoonNightKeepsTheLimit() {
        assertHeight(127L * 24000L + 18000L, 49, Result.REJECTED);
    }

    @Test
    public void otherDimensionsAreNotApplicableAtAndAboveTheLimit() {
        for (int dimension : new int[] { -2, -1, 1, 7 }) {
            for (long age : new long[] { ORDINARY_DAY, BLOOD_NIGHT }) {
                WorldClockSnapshot clock = new WorldClockSnapshot(age, age, dimension);
                assertEquals(Result.NOT_APPLICABLE, VampireBatCandidateHeightRules.evaluate(clock, 48));
                assertEquals(Result.NOT_APPLICABLE, VampireBatCandidateHeightRules.evaluate(clock, 49));
            }
        }
    }

    @Test(expected = NullPointerException.class)
    public void missingSnapshotIsRejectedEvenAtTheLimit() {
        VampireBatCandidateHeightRules.evaluate(null, 48);
    }

    private static void assertHeight(long age, int y, Result expected) {
        WorldClockSnapshot clock = new WorldClockSnapshot(age, 0L, 0);
        assertEquals("age=" + age + ", y=" + y, expected, VampireBatCandidateHeightRules.evaluate(clock, y));
    }
}
