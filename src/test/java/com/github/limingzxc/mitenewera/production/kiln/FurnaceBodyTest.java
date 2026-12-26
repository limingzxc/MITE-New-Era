package com.github.limingzxc.mitenewera.production.kiln;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.github.limingzxc.mitenewera.production.kiln.FurnaceBody.FuelDecision;

public class FurnaceBodyTest {

    @Test
    public void smallFuelThresholdsForAllSixBodies() {
        verifyHeat(FurnaceBody.CLAY, 1);
        verifyHeat(FurnaceBody.HARDENED_CLAY, 1);
        verifyHeat(FurnaceBody.SANDSTONE, 1);
        verifyHeat(FurnaceBody.COBBLESTONE, 2);
        verifyHeat(FurnaceBody.OBSIDIAN, 3);
        verifyHeat(FurnaceBody.NETHERRACK, 4);
    }

    private static void verifyHeat(FurnaceBody body, int maximum) {
        for (int level = 1; level <= 5; level++) {
            assertEquals(level <= maximum ? FuelDecision.ACCEPT : FuelDecision.TOO_HOT, body.fuel(level, false));
            for (int required = 1; required <= 4; required++) {
                assertEquals(level <= maximum && level >= required, body.canProcess(level, required));
            }
        }
    }

    @Test
    public void largeInputsAndLargeFuelAreRejectedOnlyBySoftClayWhenOtherChecksPass() {
        for (FurnaceBody body : FurnaceBody.values()) {
            assertTrue(body.acceptsInput(true, false));
            assertEquals(body != FurnaceBody.CLAY, body.acceptsInput(true, true));
            assertEquals(body == FurnaceBody.CLAY ? FuelDecision.TOO_LARGE : FuelDecision.ACCEPT, body.fuel(1, true));
            assertFalse(body.acceptsInput(false, true));
            assertFalse(body.acceptsInput(false, false));
        }
    }

    @Test
    public void p13AdmittingCharcoalDoesNotMakeItHotEnoughForCopper() {
        assertEquals(FuelDecision.ACCEPT, FurnaceBody.COBBLESTONE.fuel(1, false));
        assertFalse(FurnaceBody.COBBLESTONE.canProcess(1, 2));
        assertEquals(FuelDecision.ACCEPT, FurnaceBody.COBBLESTONE.fuel(2, false));
        assertTrue(FurnaceBody.COBBLESTONE.canProcess(2, 2));
        assertEquals(FuelDecision.TOO_HOT, FurnaceBody.SANDSTONE.fuel(2, false));
        assertFalse(FurnaceBody.SANDSTONE.canProcess(2, 1));
    }

    @Test
    public void advancedFurnacesNeverBoostOrClampHeat() {
        assertFalse(FurnaceBody.NETHERRACK.canProcess(2, 3));
        assertTrue(FurnaceBody.OBSIDIAN.canProcess(3, 3));
        assertFalse(FurnaceBody.OBSIDIAN.canProcess(4, 3));
        assertTrue(FurnaceBody.NETHERRACK.canProcess(4, 4));
    }

    @Test
    public void conflictingFuelRejectionsHaveStablePriority() {
        assertEquals(FuelDecision.NOT_FUEL, FurnaceBody.CLAY.fuel(0, true));
        assertEquals(FuelDecision.TOO_LARGE, FurnaceBody.CLAY.fuel(2, true));
        assertEquals(FuelDecision.TOO_HOT, FurnaceBody.HARDENED_CLAY.fuel(2, true));
    }

    @Test
    public void invalidAndUnspecifiedLevelsAreNeverActionable() {
        for (FurnaceBody body : FurnaceBody.values()) {
            for (int invalid : new int[] { Integer.MIN_VALUE, -1, 0 }) {
                assertEquals(FuelDecision.NOT_FUEL, body.fuel(invalid, false));
                assertFalse(body.canProcess(1, invalid));
                assertFalse(body.canProcess(invalid, 1));
            }
            assertEquals(FuelDecision.TOO_HOT, body.fuel(Integer.MAX_VALUE, false));
            assertFalse(body.canProcess(Integer.MAX_VALUE, 1));
            assertFalse(body.canProcess(1, Integer.MAX_VALUE));
        }
    }
}
