package com.github.limingzxc.mitenewera.world.spawn;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.spawn.EarthElementalSpawnRules.Ground;

/** F03-08 / COMBAT-010, given the ground directly below a natural spawn candidate. */
public class EarthElementalSpawnRulesTest {

    @Test
    public void allowsStone() {
        assertTrue(EarthElementalSpawnRules.passesNaturalSpawnGround(Ground.STONE));
    }

    @Test
    public void allowsObsidian() {
        assertTrue(EarthElementalSpawnRules.passesNaturalSpawnGround(Ground.OBSIDIAN));
    }

    @Test
    public void allowsNetherrack() {
        assertTrue(EarthElementalSpawnRules.passesNaturalSpawnGround(Ground.NETHERRACK));
    }

    @Test
    public void allowsEndStone() {
        assertTrue(EarthElementalSpawnRules.passesNaturalSpawnGround(Ground.END_STONE));
    }

    @Test
    public void rejectsCobblestone() {
        assertFalse(EarthElementalSpawnRules.passesNaturalSpawnGround(Ground.COBBLESTONE));
    }

    @Test
    public void rejectsOtherGround() {
        assertFalse(EarthElementalSpawnRules.passesNaturalSpawnGround(Ground.OTHER));
    }

    @Test
    public void rejectsMissingGround() {
        assertFalse(EarthElementalSpawnRules.passesNaturalSpawnGround(null));
    }
}
