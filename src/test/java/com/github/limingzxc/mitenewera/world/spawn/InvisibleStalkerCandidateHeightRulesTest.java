package com.github.limingzxc.mitenewera.world.spawn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.JUnitCore;

import com.github.limingzxc.mitenewera.world.spawn.InvisibleStalkerCandidateHeightRules.Result;
import com.github.limingzxc.mitenewera.world.time.WorldClockSnapshot;

/** F03-23 / WORLD-010. Times are unadjusted ticks. */
public class InvisibleStalkerCandidateHeightRulesTest {

    private static final long ORDINARY_DAY = 7L * 24000L;
    private static final long BLOOD_MOON_DAY = 31L * 24000L;
    private static final long ORDINARY_NIGHT = ORDINARY_DAY + 18000L;
    private static final long BLOOD_MOON_NIGHT = BLOOD_MOON_DAY + 18000L;

    public static void main(String[] args) {
        JUnitCore.main(InvisibleStalkerCandidateHeightRulesTest.class.getName());
    }

    @Test
    public void ordinaryNightAllowsY39() {
        assertNightHeight(ORDINARY_NIGHT, false, 39, Result.ELIGIBLE);
    }

    @Test
    public void ordinaryNightIncludesY40() {
        assertNightHeight(ORDINARY_NIGHT, false, 40, Result.ELIGIBLE);
    }

    @Test
    public void ordinaryNightRejectsY41() {
        assertNightHeight(ORDINARY_NIGHT, false, 41, Result.REJECTED);
    }

    @Test
    public void bloodMoonNightAllowsY39() {
        assertNightHeight(BLOOD_MOON_NIGHT, true, 39, Result.ELIGIBLE);
    }

    @Test
    public void bloodMoonNightIncludesY40() {
        assertNightHeight(BLOOD_MOON_NIGHT, true, 40, Result.ELIGIBLE);
    }

    @Test
    public void bloodMoonNightStillRejectsY41() {
        assertNightHeight(BLOOD_MOON_NIGHT, true, 41, Result.REJECTED);
    }

    @Test
    public void daytimeKeepsTheSameLimit() {
        for (long age : new long[] { ORDINARY_DAY, BLOOD_MOON_DAY }) {
            WorldClockSnapshot day = new WorldClockSnapshot(age, age, 0);
            assertTrue(day.isDaytime());
            assertEquals(age == BLOOD_MOON_DAY, day.isBloodMoon(false));
            assertEquals(Result.ELIGIBLE, InvisibleStalkerCandidateHeightRules.evaluate(day, 39));
            assertEquals(Result.ELIGIBLE, InvisibleStalkerCandidateHeightRules.evaluate(day, 40));
            assertEquals(Result.REJECTED, InvisibleStalkerCandidateHeightRules.evaluate(day, 41));
        }
    }

    @Test
    public void otherDimensionsAreNotApplicable() {
        for (int dimension : new int[] { -2, -1, 1, 7 }) {
            for (long age : new long[] { ORDINARY_NIGHT, BLOOD_MOON_NIGHT }) {
                WorldClockSnapshot snapshot = new WorldClockSnapshot(age, age, dimension);
                for (int y = 39; y <= 41; y++) {
                    String input = "dimension=" + dimension + ", age=" + age + ", y=" + y;
                    Result actual = InvisibleStalkerCandidateHeightRules.evaluate(snapshot, y);
                    assertEquals(input, Result.NOT_APPLICABLE, actual);
                }
            }
        }
    }

    @Test(expected = NullPointerException.class)
    public void missingSnapshotIsRejectedAtTheLimit() {
        InvisibleStalkerCandidateHeightRules.evaluate(null, 40);
    }

    private static void assertNightHeight(long age, boolean bloodMoon, int y, Result expected) {
        WorldClockSnapshot night = new WorldClockSnapshot(age, age, 0);
        assertFalse(night.isDaytime());
        assertEquals(bloodMoon, night.isBloodMoon(true));
        assertEquals(expected, InvisibleStalkerCandidateHeightRules.evaluate(night, y));
    }
}
