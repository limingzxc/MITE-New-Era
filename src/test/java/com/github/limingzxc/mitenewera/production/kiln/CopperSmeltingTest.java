package com.github.limingzxc.mitenewera.production.kiln;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

public class CopperSmeltingTest {

    @Test
    public void ignitionRequiresBothInputsAndAnOpenOutputAndCountsAsFirstCookTick() {
        KilnSmelting kiln = new KilnSmelting();
        kiln.inputCount = 1;
        kiln.tick(false);
        assertEquals(0, kiln.burn);
        kiln.inputCount = 0;
        kiln.fuelCount = 1;
        kiln.tick(false);
        assertEquals(1, kiln.fuelCount);
        kiln.inputCount = 1;
        kiln.outputCount = 8;
        kiln.tick(false);
        assertEquals(1, kiln.fuelCount);
        kiln.outputCount = 7;
        kiln.tick(false);
        assertEquals(0, kiln.fuelCount);
        assertEquals(1600, kiln.burn);
        assertEquals(1600, kiln.duration);
        assertEquals(2, kiln.heat);
        assertEquals(1, kiln.cook);
        assertEquals(1, kiln.inputCount);
    }

    @Test
    public void oneCoalCompletesExactlyEightBatchesAndDoesNotRefuelAgainstFullOutput() {
        KilnSmelting kiln = new KilnSmelting();
        kiln.inputCount = 9;
        kiln.fuelCount = 2;
        for (int tick = 1; tick <= 1600; ++tick) {
            kiln.tick(false);
            assertEquals(tick / 200, kiln.outputCount);
            assertEquals(9 - tick / 200, kiln.inputCount);
            assertEquals(tick % 200, kiln.cook);
            assertEquals(1601 - tick, kiln.burn);
            assertEquals(1, kiln.fuelCount);
        }
        kiln.tick(false);
        assertEquals(0, kiln.burn);
        assertEquals(1, kiln.fuelCount);
        kiln.tick(false);
        assertEquals(0, kiln.heat);
        kiln.outputCount = 0;
        kiln.tick(false);
        assertEquals(0, kiln.fuelCount);
        assertEquals(1, kiln.cook);
    }

    @Test
    public void blockedWithTwoTicksLeftExtinguishesAndClearsCookWithoutTakingCoal() {
        KilnSmelting kiln = nearCompletion(2);
        kiln.tick(true);
        assertEquals(0, kiln.burn);
        assertEquals(0, kiln.cook);
        assertEquals(0, kiln.outputCount);
        assertEquals(1, kiln.inputCount);
        assertEquals(1, kiln.fuelCount);
        kiln.tick(true);
        assertEquals(1, kiln.fuelCount);
        kiln.tick(false);
        assertEquals(1, kiln.cook);
    }

    @Test
    public void blockedWithLastTickCanRefuelAndCompleteBeforeNextObstructionCheck() {
        KilnSmelting kiln = nearCompletion(1);
        kiln.tick(true);
        assertEquals(1600, kiln.burn);
        assertEquals(0, kiln.fuelCount);
        assertEquals(1, kiln.outputCount);
        assertEquals(0, kiln.inputCount);
        assertEquals(0, kiln.cook);
        kiln.tick(true);
        assertEquals(0, kiln.burn);
        assertEquals(1, kiln.outputCount);
    }

    @Test
    public void lastTickWithoutSpareFuelCannotCookEvenAt199() {
        KilnSmelting kiln = nearCompletion(1);
        kiln.fuelCount = 0;
        kiln.tick(true);
        assertEquals(0, kiln.burn);
        assertEquals(0, kiln.cook);
        assertEquals(0, kiln.outputCount);
        assertEquals(1, kiln.inputCount);
        assertEquals(2, kiln.heat);
        kiln.tick(false);
        assertEquals(0, kiln.heat);
    }

    @Test
    public void missingOreOrBlockedOutputLosesProgressWhileFuelStillBurns() {
        for (boolean missingOre : new boolean[] { false, true }) {
            KilnSmelting kiln = nearCompletion(100);
            if (missingOre) kiln.inputCount = 0;
            else kiln.outputCount = 8;
            kiln.tick(false);
            assertEquals(99, kiln.burn);
            assertEquals(0, kiln.cook);
            assertEquals(missingOre ? 0 : 8, kiln.outputCount);
            kiln.inputCount = 1;
            kiln.outputCount = 0;
            kiln.tick(false);
            assertEquals(98, kiln.burn);
            assertEquals(1, kiln.cook);
        }
    }

    @Test
    public void restoreRejectsImpossibleCountersAndOverfullOrNegativeSlots() {
        KilnSmelting kiln = nearCompletion(1600);
        kiln.validate(64, 64);
        kiln.burn++;
        assertThrows(IllegalArgumentException.class, () -> kiln.validate(64, 64));
        kiln.burn = 1;
        kiln.cook = 200;
        assertThrows(IllegalArgumentException.class, () -> kiln.validate(64, 64));
        kiln.cook = 0;
        kiln.heat = 3;
        assertThrows(IllegalArgumentException.class, () -> kiln.validate(64, 64));
        kiln.heat = 2;
        kiln.outputCount = 9;
        assertThrows(IllegalArgumentException.class, () -> kiln.validate(64, 64));
        kiln.outputCount = 8;
        kiln.inputCount = 65;
        assertThrows(IllegalArgumentException.class, () -> kiln.validate(64, 64));
        kiln.inputCount = 64;
        kiln.fuelCount = -1;
        assertThrows(IllegalArgumentException.class, () -> kiln.validate(64, 64));
    }

    private static KilnSmelting nearCompletion(int burn) {
        KilnSmelting kiln = new KilnSmelting();
        kiln.inputCount = 1;
        kiln.fuelCount = 1;
        kiln.heat = 2;
        kiln.duration = 1600;
        kiln.burn = burn;
        kiln.cook = 199;
        return kiln;
    }
}
