package com.github.limingzxc.mitenewera.world.spawn;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** F03-28 / WORLD-011, candidate position only. */
public class GroundSpawnPositionRulesTest {

    @Test
    public void rejectsNegativeY() {
        assertFalse(GroundSpawnPositionRules.passesInitialCheck(-1, false, false));
    }

    @Test
    public void rejectsZeroY() {
        assertFalse(GroundSpawnPositionRules.passesInitialCheck(0, false, false));
    }

    @Test
    public void passesClearPositionAtOne() {
        assertTrue(GroundSpawnPositionRules.passesInitialCheck(1, false, false));
    }

    @Test
    public void passesOrdinaryClearPosition() {
        assertTrue(GroundSpawnPositionRules.passesInitialCheck(64, false, false));
    }

    @Test
    public void imposesNoUpperBound() {
        assertTrue(GroundSpawnPositionRules.passesInitialCheck(Integer.MAX_VALUE, false, false));
    }

    @Test
    public void rejectsLavaAlone() {
        assertFalse(GroundSpawnPositionRules.passesInitialCheck(1, true, false));
    }

    @Test
    public void rejectsFullSolidStandardCubeAlone() {
        assertFalse(GroundSpawnPositionRules.passesInitialCheck(1, false, true));
    }

    @Test
    public void rejectsBothPositionFlags() {
        assertFalse(GroundSpawnPositionRules.passesInitialCheck(1, true, true));
    }

    @Test
    public void rejectsLowYWithLava() {
        assertFalse(GroundSpawnPositionRules.passesInitialCheck(0, true, false));
    }

    @Test
    public void rejectsLowYWithFullSolidStandardCube() {
        assertFalse(GroundSpawnPositionRules.passesInitialCheck(0, false, true));
    }

    @Test
    public void rejectsAllThreeConditionsTogether() {
        assertFalse(GroundSpawnPositionRules.passesInitialCheck(0, true, true));
    }
}
