package com.github.limingzxc.mitenewera.world.spawn;

import static org.junit.Assert.assertEquals;

import org.junit.Test;
import org.junit.runner.JUnitCore;

import com.github.limingzxc.mitenewera.world.spawn.BoneLordCandidateHeightRules.Result;
import com.github.limingzxc.mitenewera.world.time.WorldClockSnapshot;

/** F03-18 / WORLD-010. All ages are unadjusted ticks. */
public class BoneLordCandidateHeightRulesTest {

    private static final long ORDINARY_DAY = 7L * 24000L;
    private static final long BLOOD_DAY = 31L * 24000L;
    private static final long NIGHT_OFFSET = 18000L;

    /** Entry point for the standalone Java 8 review fixture. */
    public static void main(String[] args) {
        JUnitCore.main(BoneLordCandidateHeightRulesTest.class.getName());
    }

    @Test
    public void ordinaryDayAndFullMoonNightKeepTheLimit() {
        assertBoundary(ORDINARY_DAY, Result.REJECTED);
        assertBoundary(ORDINARY_DAY + NIGHT_OFFSET, Result.REJECTED);
    }

    @Test
    public void bloodMoonDaytimeKeepsTheLimit() {
        assertBoundary(BLOOD_DAY, Result.REJECTED);
    }

    @Test
    public void bloodMoonNightLiftsTheLimit() {
        assertBoundary(BLOOD_DAY + NIGHT_OFFSET, Result.ELIGIBLE);
        assertHeight(BLOOD_DAY + NIGHT_OFFSET, 0, 64, Result.ELIGIBLE);
    }

    @Test
    public void bloodMoonExceptionIncludesBothNightEndpoints() {
        assertBoundary(BLOOD_DAY + 12999L, Result.REJECTED);
        assertBoundary(BLOOD_DAY + 13000L, Result.ELIGIBLE);
        assertBoundary(BLOOD_DAY + 23000L, Result.ELIGIBLE);
        assertBoundary(BLOOD_DAY + 23001L, Result.REJECTED);
    }

    @Test
    public void blueMoonNightKeepsTheLimit() {
        assertBoundary(127L * 24000L + NIGHT_OFFSET, Result.REJECTED);
    }

    @Test
    public void otherDimensionsAreNotApplicableRegardlessOfHeightOrTime() {
        long[] ages = { ORDINARY_DAY, ORDINARY_DAY + NIGHT_OFFSET, BLOOD_DAY, BLOOD_DAY + NIGHT_OFFSET };
        for (int dimension : new int[] { -2, -1, 1, 7 }) {
            for (long age : ages) {
                for (int y = 31; y <= 33; y++) {
                    assertHeight(age, dimension, y, Result.NOT_APPLICABLE);
                }
            }
        }
    }

    @Test(expected = NullPointerException.class)
    public void missingSnapshotIsRejectedEvenAtTheLimit() {
        BoneLordCandidateHeightRules.evaluate(null, 32);
    }

    private static void assertBoundary(long age, Result aboveLimit) {
        assertHeight(age, 0, 31, Result.ELIGIBLE);
        assertHeight(age, 0, 32, Result.ELIGIBLE);
        assertHeight(age, 0, 33, aboveLimit);
    }

    private static void assertHeight(long age, int dimension, int y, Result expected) {
        WorldClockSnapshot clock = new WorldClockSnapshot(age, 0L, dimension);
        String input = "age=" + age + ", dimension=" + dimension + ", y=" + y;
        assertEquals(input, expected, BoneLordCandidateHeightRules.evaluate(clock, y));
    }
}
