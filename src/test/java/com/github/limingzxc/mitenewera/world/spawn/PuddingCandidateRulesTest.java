package com.github.limingzxc.mitenewera.world.spawn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.JUnitCore;

import com.github.limingzxc.mitenewera.world.spawn.PuddingCandidateRules.Result;
import com.github.limingzxc.mitenewera.world.time.WorldClockSnapshot;

/** F03-14 / WORLD-010 for an already selected Pudding candidate. */
public class PuddingCandidateRulesTest {

    private static final WorldClockSnapshot ORDINARY_NIGHT = new WorldClockSnapshot(186000L, 186000L, 0);
    private static final WorldClockSnapshot BLOOD_MOON_NIGHT = new WorldClockSnapshot(762000L, 762000L, 0);

    /** Standalone review fixture. */
    public static void main(String[] args) {
        JUnitCore.main(PuddingCandidateRulesTest.class.getName());
    }

    @Test
    public void ordinaryNightHeightLimit() {
        assertFalse(ORDINARY_NIGHT.isDaytime());
        assertFalse(ORDINARY_NIGHT.isBloodMoon(true));
        assertEquals(Result.ELIGIBLE, PuddingCandidateRules.evaluate(ORDINARY_NIGHT, 23, true, true));
        assertEquals(Result.ELIGIBLE, PuddingCandidateRules.evaluate(ORDINARY_NIGHT, 24, true, true));
        assertEquals(Result.REJECTED, PuddingCandidateRules.evaluate(ORDINARY_NIGHT, 25, true, true));
    }

    @Test
    public void requiresStoneBelow() {
        assertEquals(Result.REJECTED, PuddingCandidateRules.evaluate(ORDINARY_NIGHT, 23, false, true));
        assertEquals(Result.REJECTED, PuddingCandidateRules.evaluate(ORDINARY_NIGHT, 24, false, true));
    }

    @Test
    public void requiresStoneAbove() {
        assertEquals(Result.REJECTED, PuddingCandidateRules.evaluate(ORDINARY_NIGHT, 23, true, false));
        assertEquals(Result.REJECTED, PuddingCandidateRules.evaluate(ORDINARY_NIGHT, 24, true, false));
    }

    @Test
    public void rejectsWithoutEitherStone() {
        assertEquals(Result.REJECTED, PuddingCandidateRules.evaluate(ORDINARY_NIGHT, 24, false, false));
    }

    @Test
    public void bloodMoonDoesNotRelaxAnyCondition() {
        assertTrue(BLOOD_MOON_NIGHT.isBloodMoon(true));
        assertEquals(Result.ELIGIBLE, PuddingCandidateRules.evaluate(BLOOD_MOON_NIGHT, 24, true, true));
        assertEquals(Result.REJECTED, PuddingCandidateRules.evaluate(BLOOD_MOON_NIGHT, 24, false, true));
        assertEquals(Result.REJECTED, PuddingCandidateRules.evaluate(BLOOD_MOON_NIGHT, 24, true, false));
        assertEquals(Result.REJECTED, PuddingCandidateRules.evaluate(BLOOD_MOON_NIGHT, 24, false, false));
        assertEquals(Result.REJECTED, PuddingCandidateRules.evaluate(BLOOD_MOON_NIGHT, 25, true, true));
    }

    @Test
    public void otherDimensionsAreNotApplicable() {
        for (int dimension : new int[] { -2, -1, 1, 7 }) {
            WorldClockSnapshot other = new WorldClockSnapshot(762000L, 762000L, dimension);
            assertEquals(Result.NOT_APPLICABLE, PuddingCandidateRules.evaluate(other, 24, true, true));
            assertEquals(Result.NOT_APPLICABLE, PuddingCandidateRules.evaluate(other, 25, false, false));
        }
    }

    @Test(expected = NullPointerException.class)
    public void requiresSnapshot() {
        PuddingCandidateRules.evaluate(null, 24, true, true);
    }
}
