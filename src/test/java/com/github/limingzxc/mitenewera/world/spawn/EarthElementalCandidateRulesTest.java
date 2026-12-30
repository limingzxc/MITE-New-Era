package com.github.limingzxc.mitenewera.world.spawn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.JUnitCore;

import com.github.limingzxc.mitenewera.world.spawn.EarthElementalCandidateRules.Result;
import com.github.limingzxc.mitenewera.world.spawn.EarthElementalSpawnRules.Ground;
import com.github.limingzxc.mitenewera.world.time.WorldClockSnapshot;

/** F03-10 / WORLD-010 and COMBAT-010 for an already selected Earth Elemental. */
public class EarthElementalCandidateRulesTest {

    private static final WorldClockSnapshot ORDINARY_NIGHT = overworld(7L * 24000L + 18000L);
    private static final WorldClockSnapshot BLOOD_MOON_NIGHT = overworld(31L * 24000L + 18000L);

    /** Standalone review fixture. */
    public static void main(String[] args) {
        JUnitCore.main(EarthElementalCandidateRulesTest.class.getName());
    }

    @Test
    public void ordinaryNight() {
        assertFalse(ORDINARY_NIGHT.isDaytime());
        assertFalse(ORDINARY_NIGHT.isBloodMoon(true));
        assertBoundaryCombinations(ORDINARY_NIGHT);
    }

    @Test
    public void bloodMoonNight() {
        assertTrue(BLOOD_MOON_NIGHT.isBloodMoon(true));
        assertBoundaryCombinations(BLOOD_MOON_NIGHT);
    }

    @Test
    public void allowedGround() {
        for (Ground ground : new Ground[] { Ground.STONE, Ground.OBSIDIAN, Ground.NETHERRACK, Ground.END_STONE }) {
            assertEquals(Result.ELIGIBLE, EarthElementalCandidateRules.evaluate(ORDINARY_NIGHT, 40, ground));
            assertEquals(Result.TOO_HIGH, EarthElementalCandidateRules.evaluate(ORDINARY_NIGHT, 41, ground));
        }
    }

    @Test
    public void otherOrMissingGround() {
        for (Ground ground : new Ground[] { Ground.OTHER, null }) {
            assertEquals(Result.INVALID_GROUND, EarthElementalCandidateRules.evaluate(BLOOD_MOON_NIGHT, 40, ground));
            assertEquals(Result.BOTH_FAILED, EarthElementalCandidateRules.evaluate(BLOOD_MOON_NIGHT, 41, ground));
        }
    }

    @Test
    public void daytime() {
        WorldClockSnapshot day = overworld(0L);
        assertTrue(day.isDaytime());
        assertEquals(Result.ELIGIBLE, EarthElementalCandidateRules.evaluate(day, 39, Ground.STONE));
        assertEquals(Result.TOO_HIGH, EarthElementalCandidateRules.evaluate(day, 64, Ground.STONE));
    }

    @Test
    public void otherDimensions() {
        for (int dimension : new int[] { -2, -1, 1, 7 }) {
            WorldClockSnapshot other = new WorldClockSnapshot(0L, 0L, dimension);
            assertEquals(Result.NOT_APPLICABLE, EarthElementalCandidateRules.evaluate(other, 40, Ground.STONE));
            assertEquals(Result.NOT_APPLICABLE, EarthElementalCandidateRules.evaluate(other, 41, Ground.COBBLESTONE));
        }
    }

    @Test(expected = NullPointerException.class)
    public void missingSnapshot() {
        EarthElementalCandidateRules.evaluate(null, 40, Ground.STONE);
    }

    private static void assertBoundaryCombinations(WorldClockSnapshot night) {
        assertEquals(Result.ELIGIBLE, EarthElementalCandidateRules.evaluate(night, 40, Ground.STONE));
        assertEquals(Result.TOO_HIGH, EarthElementalCandidateRules.evaluate(night, 41, Ground.STONE));
        assertEquals(Result.INVALID_GROUND, EarthElementalCandidateRules.evaluate(night, 40, Ground.COBBLESTONE));
        assertEquals(Result.BOTH_FAILED, EarthElementalCandidateRules.evaluate(night, 41, Ground.COBBLESTONE));
    }

    private static WorldClockSnapshot overworld(long age) {
        return new WorldClockSnapshot(age, age, 0);
    }
}
