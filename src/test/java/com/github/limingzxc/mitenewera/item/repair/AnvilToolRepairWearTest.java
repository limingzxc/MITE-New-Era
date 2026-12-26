package com.github.limingzxc.mitenewera.item.repair;

import static com.github.limingzxc.mitenewera.item.repair.AnvilToolRepairWear.plan;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.github.limingzxc.mitenewera.item.repair.AnvilDurabilityRules.Inspection;
import com.github.limingzxc.mitenewera.item.repair.RepairQuoteRules.Context;
import com.github.limingzxc.mitenewera.item.repair.RepairQuoteRules.ItemFacts;
import com.github.limingzxc.mitenewera.item.repair.RepairQuoteRules.Quote;

public class AnvilToolRepairWearTest {

    @Test
    public void p18UsesOnlyTheCurrentBatchThenTheSmallerTail() {
        Quote full = quote(600, 5);
        assertEquals(2, full.getConsumedMaterial());
        assertEquals(100, full.getResultDamage());
        Inspection first = plan(98650, 4, full, 1, 1).get();
        assertEquals(99150, first.getDamage());
        assertEquals(0, first.getStage());
        Quote tail = quote(full.getResultDamage(), 3);
        Inspection next = plan(first.getDamage(), 4, tail, 1, 1).get();
        assertEquals(99250, next.getDamage());
        assertEquals(1, next.getStage());
        assertEquals(99150, first.getDamage());
    }

    @Test
    public void materialShortageAndExplicitRatioDetermineActualWear() {
        Quote limited = quote(600, 1);
        assertEquals(250, limited.getRestoredDamage());
        Inspection result = plan(158595, 4, limited, 1, 2).get();
        assertEquals(158720, result.getDamage());
        assertEquals(2, result.getStage());
        assertFalse(result.isDestroyed());
        assertEquals(
            375,
            plan(0, 4, limited, 3, 2).get()
                .getDamage());
    }

    @Test
    public void unknownRatioOrFractionalWearCannotBeCommitted() {
        Quote one = quote(1, 1);
        assertFalse(plan(0, 4, one, 0, 1).isPresent());
        assertFalse(plan(0, 4, one, 1, 0).isPresent());
        assertFalse(plan(0, 4, one, -1, -1).isPresent());
        assertFalse(plan(0, 4, one, 1, 2).isPresent());
    }

    @Test
    public void missingOrRejectedQuotesAndOtherCategoriesAreExcluded() {
        assertFalse(plan(0, 4, null, 1, 1).isPresent());
        assertFalse(plan(0, 4, quote(0, 1), 1, 1).isPresent());
        Quote armor = quote(1000, 500, 4, 5, true);
        assertTrue(armor.canStart());
        assertFalse(plan(0, 4, armor, 1, 1).isPresent());
        assertFalse(plan(0, 2, quote(500, 5), 1, 1).isPresent());
    }

    @Test
    public void invalidSnapshotsAndAlreadyDestroyedAnvilsReject() {
        Quote batch = quote(600, 5);
        for (int damage : new int[] { -1, 198400, 198401 }) {
            assertFalse(plan(damage, 4, batch, 1, 1).isPresent());
        }
        assertFalse(plan(0, 0, batch, 1, 1).isPresent());
        assertFalse(plan(0, 43297, batch, 1, 1).isPresent());
    }

    @Test
    public void exactFinalBatchDestroysTheAnvil() {
        Inspection terminal = plan(197900, 4, quote(600, 5), 1, 1).get();
        assertEquals(198400, terminal.getDamage());
        assertTrue(terminal.isDestroyed());
        assertEquals(3, terminal.getStage());
    }

    @Test
    public void wideMultiplicationAndAdditionSaturateWithoutReducingTheRepair() {
        Quote batch = quote(Integer.MAX_VALUE, Integer.MAX_VALUE, 1, 1, false);
        Inspection terminal = plan(198399, 4, batch, Integer.MAX_VALUE, 1).get();
        assertEquals(198400, terminal.getDamage());
        assertTrue(terminal.isDestroyed());
        assertEquals(Integer.MAX_VALUE, batch.getRestoredDamage());
        assertEquals(0, batch.getResultDamage());
        assertEquals(
            1,
            plan(0, 4, batch, 1, Integer.MAX_VALUE).get()
                .getDamage());
    }

    private static Quote quote(int damage, int count) {
        return quote(1000, damage, 4, count, false);
    }

    private static Quote quote(int max, int damage, int cost, int count, boolean chainmail) {
        ItemFacts tool = new ItemFacts(
            "fixture:target",
            "0",
            "metal",
            4f,
            1,
            max,
            damage,
            cost,
            2,
            true,
            false,
            false,
            chainmail);
        ItemFacts input = new ItemFacts("fixture:m", "0", "metal", 4f, count, 0, 0, 0, 0, false, false, false, false);
        return RepairQuoteRules.quoteMaterial(tool, input, new Context(4f, 2, false, false, true));
    }
}
