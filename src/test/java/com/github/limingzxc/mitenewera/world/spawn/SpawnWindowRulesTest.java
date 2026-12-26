package com.github.limingzxc.mitenewera.world.spawn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.spawn.SpawnWindowRules.Window;

public class SpawnWindowRulesTest {

    @Test
    public void depthLimitAndNightMinimumUseTheHigherValueInTheOverworld() {
        assertEquals(16, SpawnWindowRules.densityLimit(true, 32, false, false, 0f));
        assertEquals(16, SpawnWindowRules.densityLimit(true, 32, true, true, 0f));
        assertEquals(8, SpawnWindowRules.densityLimit(true, 96, false, false, 0f));
        assertEquals(10, SpawnWindowRules.densityLimit(true, 96, false, true, 0f));
        assertEquals(12, SpawnWindowRules.densityLimit(true, 96, true, true, 0f));
        assertEquals(8, SpawnWindowRules.densityLimit(false, 32, true, true, 0f));
    }

    @Test
    public void depthIsTruncatedBeforeTheStrongholdBonusAndTheFinalLimitIsTruncatedAgain() {
        // At y=57 the depth expression is 9.75. Applying the bonus first would yield 14.
        assertEquals(13, SpawnWindowRules.densityLimit(true, 57, false, false, .5f));
        assertEquals(18, SpawnWindowRules.densityLimit(true, 96, true, false, .5f));
        assertEquals(12, SpawnWindowRules.densityLimit(false, 32, false, false, .5f));
    }

    @Test
    public void playerMayParticipateAtTheExactLocalDensityLimit() {
        assertEquals(32, SpawnWindowRules.HORIZONTAL_EXPANSION);
        assertEquals(8, SpawnWindowRules.VERTICAL_EXPANSION);
        assertTrue(SpawnWindowRules.eligible(false, false, false, 1f, 8, 8));
        assertFalse(SpawnWindowRules.eligible(false, false, false, 1f, 9, 8));
    }

    @Test
    public void excludedPlayersCannotParticipateEvenInAnEmptyArea() {
        assertFalse(SpawnWindowRules.eligible(true, false, false, 20f, 0, 8));
        assertFalse(SpawnWindowRules.eligible(false, true, false, 20f, 0, 8));
        assertFalse(SpawnWindowRules.eligible(false, false, true, 20f, 0, 8));
        assertFalse(SpawnWindowRules.eligible(false, false, false, 0f, 0, 8));
        assertFalse(SpawnWindowRules.eligible(false, false, false, -1f, 0, 8));
    }

    @Test
    public void onePlayerContributesAllChunksButOnlyTheInteriorCanSpawn() {
        Window window = new Window();
        assertEquals(0, window.size());
        window.include(0, 0);
        window.include(15.99, 15.99);
        assertEquals(289, window.size());
        assertEquals(225, window.candidateCount());
        for (int x = -9; x <= 9; x++) {
            for (int z = -9; z <= 9; z++) {
                int distance = Math.max(Math.abs(x), Math.abs(z));
                assertEquals(distance <= 8, window.contains(x, z));
                assertEquals(distance < 8, window.isCandidate(x, z));
            }
        }
    }

    @Test
    public void overlappingInteriorsWinOverBordersRegardlessOfPlayerOrder() {
        for (boolean reversed : new boolean[] { false, true }) {
            Window window = new Window();
            window.include(reversed ? 16 : 0, 0);
            window.include(reversed ? 0 : 16, 0);
            assertEquals(306, window.size());
            assertEquals(240, window.candidateCount());
            assertTrue(window.isCandidate(8, 0));
            assertTrue(window.isCandidate(-7, 0));
            assertFalse(window.isCandidate(8, 8));
            assertFalse(window.isCandidate(-8, 0));
            assertFalse(window.isCandidate(9, 0));
        }
    }

    @Test
    public void negativeFractionalPositionsAndExactChunkBoundariesUseFloor() {
        Window window = new Window();
        window.include(-.01, -16);
        window.include(-Double.MIN_VALUE, -16);
        assertEquals(289, window.size());
        assertTrue(window.contains(-9, -9));
        assertTrue(window.isCandidate(-8, -8));
        assertFalse(window.contains(8, 0));
        assertFalse(window.contains(0, -10));
        window.include(-16, -16.01);
        assertTrue(window.contains(-9, -10));
        assertTrue(window.isCandidate(-8, -9));
        assertEquals(306, window.size());
    }

    @Test
    public void invalidDensityInputsAndUnrepresentableWindowsAreRejectedWithoutChanges() {
        assertThrows(IllegalArgumentException.class, () -> SpawnWindowRules.densityLimit(true, 64, false, false, -1f));
        assertThrows(
            IllegalArgumentException.class,
            () -> SpawnWindowRules.densityLimit(true, 64, false, false, Float.NaN));
        assertThrows(IllegalArgumentException.class, () -> SpawnWindowRules.eligible(false, false, false, 1f, -1, 8));
        assertThrows(IllegalArgumentException.class, () -> SpawnWindowRules.eligible(false, false, false, 1f, 0, -1));
        Window window = new Window();
        assertThrows(IllegalArgumentException.class, () -> window.include(Double.NaN, 0));
        assertThrows(IllegalArgumentException.class, () -> window.include(0, Integer.MAX_VALUE * 16.0));
        assertThrows(IllegalArgumentException.class, () -> window.include(Integer.MIN_VALUE * 16.0, 0));
        assertEquals(0, window.size());
    }
}
