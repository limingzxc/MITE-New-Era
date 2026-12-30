package com.github.limingzxc.mitenewera.harvest.drop;

import static org.junit.Assert.assertEquals;

import java.util.Random;

import org.junit.Test;

public final class OreYieldTest {

    @Test
    public void selfDropAfterPlacementAndZeroFortuneNeverRequestABonus() {
        for (int f = 0; f <= 3; f++) assertEquals(1, OreYield.units(true, 1, f, null));
        assertEquals(1, OreYield.units(true, 0, 0, null));
        assertEquals(1, OreYield.units(false, 0, 0, null));
    }

    @Test
    public void fortuneUsesTheFloatResidualAndAtMostOneExtra() {
        for (int f = 1; f <= 3; f++) {
            float boundary = (1f + .1f * f) - 1f;
            assertEquals(2, OreYield.units(true, 0, f, roll(Math.nextDown(boundary))));
            assertEquals(1, OreYield.units(true, 0, f, roll(boundary)));
            assertEquals(2, OreYield.units(false, 1, f, roll(0)));
        }
    }

    private static Random roll(float result) {
        return new Random() {

            private boolean used;

            @Override
            public float nextFloat() {
                if (used) throw new AssertionError("Second fortune lottery");
                used = true;
                return result;
            }
        };
    }
}
