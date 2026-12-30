package com.github.limingzxc.mitenewera.world.spawn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.JUnitCore;

import com.github.limingzxc.mitenewera.world.spawn.OozeCandidateRules.Result;
import com.github.limingzxc.mitenewera.world.time.WorldClockSnapshot;

/** F03-12 / WORLD-010 for an already selected Ooze candidate. */
public class OozeCandidateRulesTest {

    private static final WorldClockSnapshot ORDINARY_NIGHT = new WorldClockSnapshot(186000L, 186000L, 0);
    private static final WorldClockSnapshot BLOOD_MOON_NIGHT = new WorldClockSnapshot(762000L, 762000L, 0);

    /** Standalone review fixture. */
    public static void main(String[] args) {
        JUnitCore.main(OozeCandidateRulesTest.class.getName());
    }

    @Test
    public void ordinaryNightHeightLimit() {
        assertFalse(ORDINARY_NIGHT.isDaytime());
        assertFalse(ORDINARY_NIGHT.isBloodMoon(true));
        assertEquals(Result.ELIGIBLE, OozeCandidateRules.evaluate(ORDINARY_NIGHT, 31, true, true));
        assertEquals(Result.ELIGIBLE, OozeCandidateRules.evaluate(ORDINARY_NIGHT, 32, true, true));
        assertEquals(Result.REJECTED, OozeCandidateRules.evaluate(ORDINARY_NIGHT, 33, true, true));
    }

    @Test
    public void missingStoneBelow() {
        assertEquals(Result.REJECTED, OozeCandidateRules.evaluate(ORDINARY_NIGHT, 31, false, true));
        assertEquals(Result.REJECTED, OozeCandidateRules.evaluate(ORDINARY_NIGHT, 32, false, true));
    }

    @Test
    public void missingStoneAbove() {
        assertEquals(Result.REJECTED, OozeCandidateRules.evaluate(ORDINARY_NIGHT, 31, true, false));
        assertEquals(Result.REJECTED, OozeCandidateRules.evaluate(ORDINARY_NIGHT, 32, true, false));
    }

    @Test
    public void neitherStonePresent() {
        assertEquals(Result.REJECTED, OozeCandidateRules.evaluate(ORDINARY_NIGHT, 31, false, false));
        assertEquals(Result.REJECTED, OozeCandidateRules.evaluate(ORDINARY_NIGHT, 32, false, false));
    }

    @Test
    public void bloodMoonDoesNotRelaxAnyCondition() {
        assertTrue(BLOOD_MOON_NIGHT.isBloodMoon(true));
        assertEquals(Result.ELIGIBLE, OozeCandidateRules.evaluate(BLOOD_MOON_NIGHT, 32, true, true));
        assertEquals(Result.REJECTED, OozeCandidateRules.evaluate(BLOOD_MOON_NIGHT, 32, true, false));
        assertEquals(Result.REJECTED, OozeCandidateRules.evaluate(BLOOD_MOON_NIGHT, 32, false, true));
        assertEquals(Result.REJECTED, OozeCandidateRules.evaluate(BLOOD_MOON_NIGHT, 32, false, false));
        assertEquals(Result.REJECTED, OozeCandidateRules.evaluate(BLOOD_MOON_NIGHT, 33, true, true));
        assertEquals(Result.REJECTED, OozeCandidateRules.evaluate(BLOOD_MOON_NIGHT, 33, true, false));
        assertEquals(Result.REJECTED, OozeCandidateRules.evaluate(BLOOD_MOON_NIGHT, 33, false, true));
        assertEquals(Result.REJECTED, OozeCandidateRules.evaluate(BLOOD_MOON_NIGHT, 33, false, false));
    }

    @Test
    public void otherDimensions() {
        for (int dimension : new int[] { -2, -1, 1, 7 }) {
            WorldClockSnapshot other = new WorldClockSnapshot(762000L, 762000L, dimension);
            assertEquals(Result.NOT_APPLICABLE, OozeCandidateRules.evaluate(other, 32, true, true));
            assertEquals(Result.NOT_APPLICABLE, OozeCandidateRules.evaluate(other, 33, false, false));
        }
    }

    @Test(expected = NullPointerException.class)
    public void missingSnapshot() {
        OozeCandidateRules.evaluate(null, 32, true, true);
    }
}
