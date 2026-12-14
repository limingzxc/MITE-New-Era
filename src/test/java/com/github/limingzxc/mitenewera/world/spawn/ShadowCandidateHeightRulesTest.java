package com.github.limingzxc.mitenewera.world.spawn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.JUnitCore;

import com.github.limingzxc.mitenewera.world.spawn.ShadowCandidateHeightRules.Result;
import com.github.limingzxc.mitenewera.world.time.WorldClockSnapshot;

/** F03-09 / WORLD-001..003 and WORLD-010. All times are raw ages unless stated otherwise. */
public class ShadowCandidateHeightRulesTest {

    private static final long BLOOD_DAY_START = 31L * 24000L;
    private static final long BLOOD_NIGHT = BLOOD_DAY_START + 18000L;

    /** Entry point for the standalone Java 8 review fixture. */
    public static void main(String[] args) {
        JUnitCore.main(ShadowCandidateHeightRulesTest.class.getName());
    }

    @Test
    public void ordinaryNightKeepsTheInclusiveHeightLimit() {
        WorldClockSnapshot ordinary = overworld(7L * 24000L + 18000L);

        assertEquals(Result.ELIGIBLE, ShadowCandidateHeightRules.evaluate(ordinary, 31, false));
        assertEquals(Result.ELIGIBLE, ShadowCandidateHeightRules.evaluate(ordinary, 32, false));
        assertEquals(Result.REJECTED, ShadowCandidateHeightRules.evaluate(ordinary, 33, true));
    }

    @Test
    public void desertAllowsHigherCandidatesOnBloodMoonNight() {
        WorldClockSnapshot night = overworld(BLOOD_NIGHT);

        assertEquals(Result.ELIGIBLE, ShadowCandidateHeightRules.evaluate(night, 33, true));
        assertEquals(Result.ELIGIBLE, ShadowCandidateHeightRules.evaluate(night, 64, true));
    }

    @Test
    public void bloodMoonDateDuringDayDoesNotLiftTheLimit() {
        WorldClockSnapshot day = overworld(BLOOD_DAY_START);

        assertTrue(day.isBloodMoon(false));
        assertEquals(Result.ELIGIBLE, ShadowCandidateHeightRules.evaluate(day, 32, true));
        assertEquals(Result.REJECTED, ShadowCandidateHeightRules.evaluate(day, 33, true));
    }

    @Test
    public void eveningExceptionStartsAtAdjustedTime19000() {
        assertDesertHeight(BLOOD_DAY_START + 12999L, 18999, Result.REJECTED);
        assertDesertHeight(BLOOD_DAY_START + 13000L, 19000, Result.ELIGIBLE);
    }

    @Test
    public void morningExceptionEndsAfterAdjustedTime5000() {
        assertDesertHeight(BLOOD_DAY_START + 23000L, 5000, Result.ELIGIBLE);
        assertDesertHeight(BLOOD_DAY_START + 23001L, 5001, Result.REJECTED);
    }

    @Test
    public void displayedDayCannotStartOrEndTheBloodMoonEarly() {
        WorldClockSnapshot early = overworld(BLOOD_NIGHT - 24000L);
        WorldClockSnapshot before = overworld(BLOOD_NIGHT - 1L);
        WorldClockSnapshot after = overworld(BLOOD_NIGHT);

        assertEquals(32, early.getDayOfWorld());
        assertEquals(31L, early.getMoonEventDay());
        assertEquals(Result.REJECTED, ShadowCandidateHeightRules.evaluate(early, 33, true));
        assertEquals(32, before.getDayOfWorld());
        assertEquals(33, after.getDayOfWorld());
        assertEquals(32L, before.getMoonEventDay());
        assertEquals(32L, after.getMoonEventDay());
        assertEquals(Result.ELIGIBLE, ShadowCandidateHeightRules.evaluate(before, 33, true));
        assertEquals(Result.ELIGIBLE, ShadowCandidateHeightRules.evaluate(after, 33, true));
    }

    @Test
    public void nextMoonEventDayDoesNotInheritTheException() {
        WorldClockSnapshot last = overworld(BLOOD_DAY_START + 23999L);
        WorldClockSnapshot next = overworld(BLOOD_DAY_START + 24000L);
        WorldClockSnapshot nextNight = overworld(BLOOD_NIGHT + 24000L);

        assertEquals(33, last.getDayOfWorld());
        assertEquals(33, next.getDayOfWorld());
        assertEquals(32L, last.getMoonEventDay());
        assertEquals(33L, next.getMoonEventDay());
        assertTrue(last.isBloodMoon(false));
        assertFalse(next.isBloodMoon(false));
        assertEquals(Result.REJECTED, ShadowCandidateHeightRules.evaluate(last, 33, true));
        assertEquals(Result.REJECTED, ShadowCandidateHeightRules.evaluate(next, 33, true));
        assertEquals(Result.REJECTED, ShadowCandidateHeightRules.evaluate(nextNight, 33, true));
    }

    @Test
    public void blueMoonNightDoesNotQualifyAsBloodMoonNight() {
        WorldClockSnapshot blue = overworld(127L * 24000L + 18000L);

        assertTrue(blue.isBlueMoon(true));
        assertEquals(Result.REJECTED, ShadowCandidateHeightRules.evaluate(blue, 33, true));
    }

    @Test
    public void nonDesertKeepsTheLimitOnBloodMoonNight() {
        WorldClockSnapshot night = overworld(BLOOD_NIGHT);

        assertEquals(Result.ELIGIBLE, ShadowCandidateHeightRules.evaluate(night, 32, false));
        assertEquals(Result.REJECTED, ShadowCandidateHeightRules.evaluate(night, 33, false));
    }

    @Test
    public void vanillaDaylightClockCannotSuppressOrGrantTheException() {
        WorldClockSnapshot night = new WorldClockSnapshot(BLOOD_NIGHT, BLOOD_DAY_START, 0);
        WorldClockSnapshot day = new WorldClockSnapshot(BLOOD_DAY_START, BLOOD_NIGHT, 0);

        assertEquals(Result.ELIGIBLE, ShadowCandidateHeightRules.evaluate(night, 33, true));
        assertEquals(Result.REJECTED, ShadowCandidateHeightRules.evaluate(day, 33, true));
    }

    @Test
    public void otherDimensionsAreNotApplicableOnEitherSideOfTheLimit() {
        for (int dimension : new int[] { -2, -1, 1, 7 }) {
            WorldClockSnapshot other = new WorldClockSnapshot(BLOOD_NIGHT, 0L, dimension);
            assertEquals(Result.NOT_APPLICABLE, ShadowCandidateHeightRules.evaluate(other, 32, false));
            assertEquals(Result.NOT_APPLICABLE, ShadowCandidateHeightRules.evaluate(other, 33, true));
        }
    }

    @Test(expected = NullPointerException.class)
    public void missingSnapshotIsRejected() {
        ShadowCandidateHeightRules.evaluate(null, 33, true);
    }

    private static WorldClockSnapshot overworld(long age) {
        return new WorldClockSnapshot(age, age, 0);
    }

    private static void assertDesertHeight(long age, int adjustedTime, Result expected) {
        WorldClockSnapshot clock = overworld(age);
        assertEquals(adjustedTime, clock.getAdjustedTimeOfDay());
        assertEquals(expected, ShadowCandidateHeightRules.evaluate(clock, 33, true));
    }
}
