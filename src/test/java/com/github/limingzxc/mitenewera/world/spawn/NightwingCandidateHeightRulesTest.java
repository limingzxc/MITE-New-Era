package com.github.limingzxc.mitenewera.world.spawn;

import static org.junit.Assert.assertEquals;

import org.junit.Test;
import org.junit.runner.JUnitCore;

import com.github.limingzxc.mitenewera.world.spawn.NightwingCandidateHeightRules.Result;
import com.github.limingzxc.mitenewera.world.time.WorldClockSnapshot;

/** F03-17 / WORLD-001..003 and WORLD-010. All time inputs are raw ticks. */
public class NightwingCandidateHeightRulesTest {

    private static final long ORDINARY_DAY = 7L * 24000L;
    private static final long BLOOD_DAY = 31L * 24000L;
    private static final long BLOOD_NIGHT = BLOOD_DAY + 18000L;

    /** Entry point for the standalone Java 8 review fixture. */
    public static void main(String[] args) {
        JUnitCore.main(NightwingCandidateHeightRulesTest.class.getName());
    }

    @Test
    public void atAndBelowLimitPassByDayAndNight() {
        for (long age : new long[] { ORDINARY_DAY, ORDINARY_DAY + 18000L, BLOOD_DAY, BLOOD_NIGHT }) {
            assertHeight(age, 31, Result.ELIGIBLE);
            assertHeight(age, 32, Result.ELIGIBLE);
        }
    }

    @Test
    public void ordinaryDayAndNightRejectAboveLimit() {
        assertHeight(ORDINARY_DAY, 33, Result.REJECTED);
        assertHeight(ORDINARY_DAY + 18000L, 33, Result.REJECTED);
    }

    @Test
    public void bloodMoonDayStillRejectsAboveLimit() {
        assertHeight(BLOOD_DAY, 33, Result.REJECTED);
    }

    @Test
    public void bloodMoonNightAllowsHigherCandidates() {
        assertHeight(BLOOD_NIGHT, 33, Result.ELIGIBLE);
        assertHeight(BLOOD_NIGHT, 64, Result.ELIGIBLE);
    }

    @Test
    public void nightIncludesDuskAndDawnEndpoints() {
        assertHeight(BLOOD_DAY + 12999L, 33, Result.REJECTED);
        assertHeight(BLOOD_DAY + 13000L, 33, Result.ELIGIBLE);
        assertHeight(BLOOD_DAY + 23000L, 33, Result.ELIGIBLE);
        assertHeight(BLOOD_DAY + 23001L, 33, Result.REJECTED);
    }

    @Test
    public void blueMoonNightDoesNotCountAsBloodMoon() {
        assertHeight(127L * 24000L + 18000L, 33, Result.REJECTED);
    }

    @Test
    public void rawAgeDeterminesTheNightException() {
        WorldClockSnapshot day = new WorldClockSnapshot(BLOOD_DAY, BLOOD_NIGHT, 0);
        WorldClockSnapshot night = new WorldClockSnapshot(BLOOD_NIGHT, BLOOD_DAY, 0);

        assertEquals(Result.REJECTED, NightwingCandidateHeightRules.evaluate(day, 33));
        assertEquals(Result.ELIGIBLE, NightwingCandidateHeightRules.evaluate(night, 33));
    }

    @Test
    public void otherDimensionsAreOutsideThisFilter() {
        for (int dimension : new int[] { -2, -1, 1, 7 }) {
            for (long age : new long[] { ORDINARY_DAY, BLOOD_NIGHT }) {
                WorldClockSnapshot other = new WorldClockSnapshot(age, age, dimension);
                assertEquals(Result.NOT_APPLICABLE, NightwingCandidateHeightRules.evaluate(other, 32));
                assertEquals(Result.NOT_APPLICABLE, NightwingCandidateHeightRules.evaluate(other, 33));
            }
        }
    }

    @Test(expected = NullPointerException.class)
    public void snapshotIsRequiredEvenAtTheLimit() {
        NightwingCandidateHeightRules.evaluate(null, 32);
    }

    private static void assertHeight(long age, int y, Result expected) {
        WorldClockSnapshot clock = new WorldClockSnapshot(age, age, 0);
        assertEquals("age=" + age + ", y=" + y, expected, NightwingCandidateHeightRules.evaluate(clock, y));
    }
}
