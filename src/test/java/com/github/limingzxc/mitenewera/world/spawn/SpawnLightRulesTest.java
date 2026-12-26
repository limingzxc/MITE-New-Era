package com.github.limingzxc.mitenewera.world.spawn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.Random;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.time.WorldClockSnapshot;

public class SpawnLightRulesTest {

    @Test
    public void daytimeSkipsOnlyOutdoorUndeadWithoutDrawing() {
        WorldClockSnapshot day = new WorldClockSnapshot(0, 15000, 0);
        assertTrue(SpawnLightRules.skipChunk(day, true, true, new Draws()));
        assertFalse(SpawnLightRules.skipChunk(day, true, false, new Draws()));
        assertFalse(SpawnLightRules.skipChunk(day, false, true, new Draws()));
        assertFalse(SpawnLightRules.skipChunk(day, false, false, new Draws()));
    }

    @Test
    public void indoorNightNeverDrawsEvenOnABlueMoon() {
        assertFalse(SpawnLightRules.skipChunk(night(128), false, true, new Draws()));
        assertFalse(SpawnLightRules.skipChunk(night(128), false, false, new Draws()));
    }

    @Test
    public void outdoorNightUsesEachMoonBoundAndContinuesOnlyOnZero() {
        checkNight(128, 54);
        checkNight(32, 2);
        checkNight(8, 3);
        checkNight(4, 6);
        checkNight(1, 4);
    }

    @Test
    public void skyRejectionStopsBeforeTheBlockRollEvenInDarkness() {
        checkLight(false, 1, 0, false, 32, 0);
        checkLight(false, 15, 0, true, 32, 14);
        checkLight(true, 15, 0, true, 32, 15, 8, 0);
        checkLight(true, 0, 0, false, 32, 0, 5, 0);
    }

    @Test
    public void shelteredBlockLightFiveCannotPassEvenTheHighestRoll() {
        checkLight(true, 0, 4, false, 32, 31, 5, 4);
        checkLight(false, 0, 4, false, 32, 31, 5, 3);
        checkLight(false, 0, 5, false, 32, 31, 5, 4);
    }

    @Test
    public void exposedBlockLightSevenPassesOnlyAtSeven() {
        checkLight(true, 0, 7, true, 32, 0, 8, 7);
        checkLight(false, 0, 7, true, 32, 0, 8, 6);
        checkLight(false, 0, 8, true, 32, 0, 8, 7);
        checkLight(false, 0, 15, true, 32, 0, 8, 7);
    }

    @Test
    public void invalidLightIsRejectedBeforeEitherRoll() {
        for (int bad : new int[] { -1, 16 }) {
            assertThrows(IllegalArgumentException.class, () -> SpawnLightRules.passesLight(bad, 0, true, new Draws()));
            assertThrows(
                IllegalArgumentException.class,
                () -> SpawnLightRules.passesLight(15, bad, false, new Draws()));
        }
    }

    @Test
    public void correctedSunriseAndSunsetDoNotChangeTheUnadjustedMoonDay() {
        for (int raw : new int[] { 23000, 13000, 18000 }) {
            WorldClockSnapshot edge = new WorldClockSnapshot(31L * 24000 + raw, 0, 0);
            Draws draws = new Draws(2, 0);
            assertFalse(SpawnLightRules.skipChunk(edge, true, true, draws));
            draws.verify();
        }
        for (int raw : new int[] { 23001, 12999 }) {
            WorldClockSnapshot day = new WorldClockSnapshot(31L * 24000 + raw, 0, 0);
            assertTrue(SpawnLightRules.skipChunk(day, true, true, new Draws()));
        }
    }

    @Test
    public void specialOverworldEventsDoNotLeakIntoOtherDimensions() {
        for (int bucket : new int[] { 32, 128 }) {
            WorldClockSnapshot elsewhere = new WorldClockSnapshot(night(bucket).getRawAge(), 0, -1);
            Draws draws = new Draws(3, 2);
            assertTrue(SpawnLightRules.skipChunk(elsewhere, true, false, draws));
            draws.verify();
        }
    }

    @Test
    public void everyStoredLightAndWeatherAdjustedLightLevelHasTheExpectedPassCount() {
        for (int bound : new int[] { 5, 8 }) {
            for (int sky = 0; sky <= 15; sky++) {
                for (int block = 0; block <= 15; block++) {
                    int accepted = 0;
                    for (int a = 0; a < 32; a++) {
                        for (int b = 0; b < bound; b++) {
                            Draws draws = a < sky ? new Draws(32, a) : new Draws(32, a, bound, b);
                            if (SpawnLightRules.passesLight(sky, block, bound == 8, draws)) accepted++;
                            draws.verify();
                        }
                    }
                    assertEquals((32 - sky) * Math.max(0, bound - block), accepted);
                }
            }
        }
    }

    private static WorldClockSnapshot night(int bucket) {
        return new WorldClockSnapshot((bucket - 1L) * 24000L + 15000L, 0, 0);
    }

    private static void checkNight(int bucket, int bound) {
        for (int roll = 0; roll < bound; roll++) {
            for (boolean undead : new boolean[] { false, true }) {
                Draws draws = new Draws(bound, roll);
                assertEquals(roll != 0, SpawnLightRules.skipChunk(night(bucket), true, undead, draws));
                draws.verify();
            }
        }
    }

    private static void checkLight(boolean expected, int sky, int block, boolean exposed, int... script) {
        Draws draws = new Draws(script);
        assertEquals(expected, SpawnLightRules.passesLight(sky, block, exposed, draws));
        draws.verify();
    }

    private static final class Draws extends Random {

        private final int[] script;
        private int index;

        Draws(int... script) {
            this.script = script;
        }

        @Override
        public int nextInt(int bound) {
            assertTrue("Unexpected draw", index < script.length);
            assertEquals(script[index++], bound);
            return script[index++];
        }

        @Override
        protected int next(int bits) {
            throw new AssertionError("Expected bounded nextInt");
        }

        void verify() {
            assertEquals("Missing draw", script.length, index);
        }
    }
}
