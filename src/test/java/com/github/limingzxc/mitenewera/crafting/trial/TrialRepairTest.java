package com.github.limingzxc.mitenewera.crafting.trial;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;

import org.junit.Test;

import com.github.limingzxc.mitenewera.crafting.CraftingQuoteRules.Quote;
import com.github.limingzxc.mitenewera.crafting.CraftingQuoteRules.Reason;
import com.github.limingzxc.mitenewera.crafting.CraftingSessionRules;
import com.github.limingzxc.mitenewera.crafting.CraftingSessionRules.Observation;
import com.github.limingzxc.mitenewera.crafting.CraftingSessionRules.State;
import com.github.limingzxc.mitenewera.crafting.CraftingSessionRules.Status;
import com.github.limingzxc.mitenewera.crafting.trial.TrialRecipe.Bench;

public class TrialRepairTest {

    @Test
    public void allPairsUseTheirActualSlotsAndHalfProductionDifficulty() {
        for (int left = 0; left < 8; left++) {
            for (int right = left + 1; right < 9; right++) {
                TrialRepair repair = TrialRepair.quote(left, 3800, right, 3000, 4800, null);
                assertEquals(2000, repair.damage);
                Quote quote = repair.observe(Bench.COPPER, 0, true, false, 0)
                    .getQuote();
                assertEquals(
                    Arrays.asList(left, right),
                    quote.getMatch()
                        .getMatchedInputSlots());
                assertTrue(
                    quote.getMatch()
                        .getRecipe()
                        .isXpExempt());
                assertEquals(
                    600f,
                    quote.getTerms()
                        .getDifficulty(),
                    0f);
                assertEquals(
                    187,
                    quote.getTerms()
                        .getPeriodTicks());
                assertEquals(
                    0,
                    quote.getTerms()
                        .getXpCost());
            }
        }
    }

    @Test
    public void onlyLiveWornToolsInDistinctGridSlotsAreEligible() {
        for (int invalid : new int[] { -1, 0, 4800, 4801, Integer.MAX_VALUE }) {
            assertNull(TrialRepair.quote(0, invalid, 8, 12, 4800, null));
            assertNull(TrialRepair.quote(0, 12, 8, invalid, 4800, null));
        }
        assertNull(TrialRepair.quote(-1, 1, 8, 2, 4800, null));
        assertNull(TrialRepair.quote(1, 1, 1, 2, 4800, null));
        assertNull(TrialRepair.quote(0, 1, 9, 2, 4800, null));
        assertEquals(4798, TrialRepair.quote(0, 4799, 8, 4799, 4800, null).damage);
        assertEquals(0, TrialRepair.quote(0, 1, 8, 1, 4800, null).damage);
    }

    @Test
    public void gateAndClockUseTheSameBenchAndPlayerAsManufacturing() {
        TrialRepair repair = TrialRepair.quote(0, 3800, 8, 3000, 4800, null);
        assertEquals(
            Reason.STATION_REQUIRED,
            repair.observe(Bench.HAND, 0, true, false, 0)
                .getQuote()
                .getReason());
        assertEquals(
            Reason.STATION_MATERIAL_LOW,
            repair.observe(Bench.FLINT, 0, true, false, 0)
                .getQuote()
                .getReason());
        assertEquals(
            Reason.UPPER_BODY_IN_WEB,
            repair.observe(Bench.COPPER, 0, true, true, 0)
                .getQuote()
                .getReason());
        Quote paused = repair.observe(Bench.COPPER, 200, false, false, 0)
            .getQuote();
        assertTrue(paused.canStart());
        assertFalse(paused.canAdvance());
        assertEquals(
            174,
            paused.getTerms()
                .getPeriodTicks());
    }

    @Test
    public void sameTotalDoesNotAuthorizeSwappingWearOrMovingAnInput() {
        TrialRepair order = TrialRepair.quote(0, 3800, 8, 3000, 4800, null);
        assertSame(order, TrialRepair.quote(0, 3800, 8, 3000, 4800, order));
        Observation start = order.observe(Bench.COPPER, 0, true, false, 1);
        State running = CraftingSessionRules.start(CraftingSessionRules.select(start), false);
        for (TrialRepair changed : new TrialRepair[] { TrialRepair.quote(0, 3700, 8, 3100, 4800, order),
            TrialRepair.quote(1, 3800, 8, 3000, 4800, order) }) {
            Observation current = changed.observe(Bench.COPPER, 0, true, false, 1);
            assertEquals(
                Status.RESET,
                CraftingSessionRules.tick(running, current, true, true, true)
                    .getStatus());
        }
    }
}
