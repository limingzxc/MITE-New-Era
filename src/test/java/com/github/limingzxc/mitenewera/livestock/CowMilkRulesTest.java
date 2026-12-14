package com.github.limingzxc.mitenewera.livestock;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.github.limingzxc.mitenewera.livestock.CowMilkRules.Milking;
import com.github.limingzxc.mitenewera.livestock.CowMilkRules.Production;

public class CowMilkRulesTest {

    @Test
    public void startsFullAndClampsOnlyOutsideTheMilkRange() {
        assertEquals(100, CowMilkRules.INITIAL_MILK);
        assertEquals(0, CowMilkRules.clampMilk(Integer.MIN_VALUE));
        assertEquals(0, CowMilkRules.clampMilk(-1));
        for (int milk = 0; milk <= 100; milk++) {
            assertEquals(milk, CowMilkRules.clampMilk(milk));
        }
        assertEquals(100, CowMilkRules.clampMilk(101));
        assertEquals(100, CowMilkRules.clampMilk(Integer.MAX_VALUE));
    }

    @Test
    public void oneSettlementUsesAllProductionAndCannotCreditItAgain() {
        Production first = CowMilkRules.produceGoods(37, 12);
        assertEquals(49, first.getMilk());
        assertEquals(0, first.getRemainingProduction());
        Production next = CowMilkRules.produceGoods(first.getMilk(), first.getRemainingProduction());
        assertEquals(49, next.getMilk());
        assertEquals(0, next.getRemainingProduction());
    }

    @Test
    public void saturationDiscardsAllExcessEvenAtFullMilkOrMaximumProduction() {
        for (int[] input : new int[][] { { 95, 6 }, { 100, 1 }, { 1, Integer.MAX_VALUE } }) {
            Production result = CowMilkRules.produceGoods(input[0], input[1]);
            assertEquals(100, result.getMilk());
            assertEquals(0, result.getRemainingProduction());
        }
    }

    @Test
    public void productionRequiresANonnegativeCounterAndUsesClampedStartingMilk() {
        assertEquals(
            7,
            CowMilkRules.produceGoods(-9, 7)
                .getMilk());
        assertEquals(
            100,
            CowMilkRules.produceGoods(101, 0)
                .getMilk());
        assertThrows(IllegalArgumentException.class, () -> CowMilkRules.produceGoods(100, -1));
    }

    @Test
    public void anEmptyContainerNeedsTheFullVolumeAndOnlyTheServerDebitsIt() {
        int[] thresholds = { 25, 50, 75, 100 };
        for (int volume = 1; volume <= thresholds.length; volume++) {
            int threshold = thresholds[volume - 1];
            checkBothSides(threshold - 1, true, volume, false, threshold - 1);
            checkBothSides(threshold, true, volume, true, 0);
            checkBothSides(100, false, volume, false, 100);
        }
        checkBothSides(73, true, 2, true, 23);
    }

    @Test
    public void fourSingleVolumesExhaustTheInitialSupply() {
        int milk = CowMilkRules.INITIAL_MILK;
        for (int expected : new int[] { 75, 50, 25, 0 }) {
            Milking result = CowMilkRules.tryMilk(milk, true, 1, true);
            assertTrue(result.isEligible());
            milk = result.getRemainingMilk();
            assertEquals(expected, milk);
        }
        checkBothSides(milk, true, 1, false, 0);
    }

    @Test
    public void milkingClampsTheInputBeforeCheckingAndCharging() {
        Milking low = CowMilkRules.tryMilk(-1, true, 1, true);
        assertFalse(low.isEligible());
        assertEquals(0, low.getRemainingMilk());
        Milking high = CowMilkRules.tryMilk(Integer.MAX_VALUE, true, 1, true);
        assertTrue(high.isEligible());
        assertEquals(75, high.getRemainingMilk());
    }

    @Test
    public void aVolumeBeyondCapacityCannotWrapIntoAnAffordableCost() {
        checkBothSides(100, true, 5, false, 100);
        // At this volume, multiplying by 25 in a signed int would wrap to 4.
        checkBothSides(100, true, 171_798_692, false, 100);
        checkBothSides(100, true, Integer.MAX_VALUE, false, 100);
    }

    @Test
    public void nonpositiveVolumeIsInvalidEvenForAClientCheck() {
        assertThrows(IllegalArgumentException.class, () -> CowMilkRules.tryMilk(100, true, 0, false));
        assertThrows(IllegalArgumentException.class, () -> CowMilkRules.tryMilk(0, true, -1, true));
    }

    private static void checkBothSides(int milk, boolean empty, int volume, boolean eligible, int serverMilk) {
        Milking client = CowMilkRules.tryMilk(milk, empty, volume, false);
        assertEquals(eligible, client.isEligible());
        assertEquals(milk, client.getRemainingMilk());
        Milking server = CowMilkRules.tryMilk(milk, empty, volume, true);
        assertEquals(eligible, server.isEligible());
        assertEquals(serverMilk, server.getRemainingMilk());
    }
}
