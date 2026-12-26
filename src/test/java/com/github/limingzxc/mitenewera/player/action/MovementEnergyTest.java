package com.github.limingzxc.mitenewera.player.action;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class MovementEnergyTest {

    @Test
    public void noEnergySlowsWalkAndAirControlWithoutChangingAvailableEnergy() {
        assertEquals(1f, MovementEnergy.VANILLA.factor(), 0f);
        assertEquals(1f, MovementEnergy.AVAILABLE.factor(), 0f);
        assertEquals(.75f, MovementEnergy.DEPLETED.factor(), 0f);
    }

    @Test
    public void bothStoresMustBeEmptyToDenyOrdinarySprinting() {
        assertTrue(MovementEnergy.VANILLA.maySprint(false));
        assertTrue(MovementEnergy.AVAILABLE.maySprint(false));
        assertFalse(MovementEnergy.DEPLETED.maySprint(false));
        assertTrue(MovementEnergy.DEPLETED.maySprint(true));
    }
}
