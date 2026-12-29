package com.github.limingzxc.mitenewera.player.progression;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

public class RespawnExperienceTest {

    @Test
    public void pc020OrdinaryDeathAndKeepInventory() {
        for (int[] pair : new int[][] { { 0, -20 }, { 19, -1 }, { 20, 0 }, { 650, 0 }, { -790, -800 }, { -800, -800 },
            { -780, -800 }, { -1, -21 } }) {
            assertEquals(pair[1], ProgressionRules.respawnExperience(pair[0], false));
            assertEquals(pair[0], ProgressionRules.respawnExperience(pair[0], true));
        }
        assertThrows(IllegalArgumentException.class, () -> ProgressionRules.respawnExperience(-801, false));
    }

    @Test
    public void pc021OnlyPositiveThirdBecomesOrbs() {
        assertEquals(333, ProgressionRules.deathAward(1000, false));
        assertEquals(0, ProgressionRules.deathAward(1000, true));
        assertEquals(0, ProgressionRules.deathAward(-780, false));
        assertEquals(0, ProgressionRules.deathAward(2, false));
        assertEquals(1, ProgressionRules.deathAward(3, false));
    }
}
