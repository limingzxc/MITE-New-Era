package com.github.limingzxc.mitenewera.production.kiln;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

public class FurnaceFuelTest {

    @Test
    public void heatAndDurationAreIndependent() {
        verify(FurnaceFuel.CHARCOAL, 1, 1600);
        verify(FurnaceFuel.COAL, 2, 1600);
        verify(FurnaceFuel.LAVA_BUCKET, 3, 3200);
        verify(FurnaceFuel.BLAZE_ROD, 4, 2400);
    }

    private static void verify(FurnaceFuel fuel, int heat, int ticks) {
        assertEquals(heat, fuel.heat);
        assertEquals(ticks, fuel.burnTicks);
    }

    @Test
    public void overheatedCandidateCannotConsumeFuelOrFinishTheLastTick() {
        for (FurnaceFuel fuel : new FurnaceFuel[] { FurnaceFuel.LAVA_BUCKET, FurnaceFuel.BLAZE_ROD }) {
            KilnSmelting kiln = new KilnSmelting();
            kiln.inputCount = kiln.fuelCount = 1;
            kiln.fuelHeat = fuel.heat;
            kiln.burn = 1;
            kiln.heat = 2;
            kiln.cook = 199;
            kiln.duration = 1600;
            assertFalse(kiln.canSmelt(fuel.heat));
            assertThrows(IllegalArgumentException.class, () -> kiln.validate(64, 64));
            kiln.tick(true);
            assertEquals(1, kiln.inputCount);
            assertEquals(1, kiln.fuelCount);
            assertEquals(0, kiln.outputCount);
            assertEquals(0, kiln.cook);
            assertEquals(0, kiln.burn);
        }
    }
}
