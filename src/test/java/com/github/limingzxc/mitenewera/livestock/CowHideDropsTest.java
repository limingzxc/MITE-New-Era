package com.github.limingzxc.mitenewera.livestock;

import static org.junit.Assert.assertEquals;

import java.util.Random;

import org.junit.Test;

public class CowHideDropsTest {

    @Test
    public void eachBaseRollYieldsOneToThreeWithoutLooting() {
        for (int base = 0; base < 3; base++) {
            assertEquals(base + 1, base + CowHideDrops.addend(true, new Random(0), 1));
        }
    }

    @Test
    public void lootingNeverDrawsOrAddsABonus() {
        Random random = new Random(42);
        for (int bound : new int[] { 1, 2, 3, 4, 256 }) {
            assertEquals(1, CowHideDrops.addend(true, random, bound));
        }
        assertEquals(new Random(42).nextLong(), random.nextLong());
    }

    @Test
    public void excludedHostUsesOriginalDrawExactlyOnce() {
        Random expected = new Random(42);
        Random actual = new Random(42);
        for (int bound : new int[] { 1, 4, 7 }) {
            assertEquals(expected.nextInt(bound), CowHideDrops.addend(false, actual, bound));
        }
        assertEquals(expected.nextLong(), actual.nextLong());
    }
}
