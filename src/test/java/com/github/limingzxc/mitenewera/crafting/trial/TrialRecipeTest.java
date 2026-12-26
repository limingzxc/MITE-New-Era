package com.github.limingzxc.mitenewera.crafting.trial;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;

import org.junit.Test;

import com.github.limingzxc.mitenewera.crafting.CraftingQuoteRules.Quote;
import com.github.limingzxc.mitenewera.crafting.CraftingQuoteRules.Reason;
import com.github.limingzxc.mitenewera.crafting.CraftingRecipe.Stack;
import com.github.limingzxc.mitenewera.crafting.CraftingSessionRules;
import com.github.limingzxc.mitenewera.crafting.CraftingSessionRules.Observation;
import com.github.limingzxc.mitenewera.crafting.CraftingSessionRules.ResetReason;
import com.github.limingzxc.mitenewera.crafting.CraftingSessionRules.State;
import com.github.limingzxc.mitenewera.crafting.OrderedCraftingRules.Grid;
import com.github.limingzxc.mitenewera.crafting.trial.TrialRecipe.Bench;

public class TrialRecipeTest {

    @Test
    public void cataloguePatternsAndTrialPeriodsAreBoundToTheirQuotedOutputs() {
        check(TrialRecipe.FLINT, 306, Bench.HAND, "flint", 1, 50);
        check(TrialRecipe.SINEW, 713, Bench.HAND, "sinew", 4, 50);
        check(TrialRecipe.KNIFE, 651, Bench.HAND, "flint_knife", 1, 75);
        check(TrialRecipe.FLINT_BENCH, 582, Bench.HAND, "flint_bench", 1, 100);
        check(TrialRecipe.PLANKS, 783, Bench.FLINT, "planks", 4, 41);
        check(TrialRecipe.COPPER_BENCH, 598, Bench.FLINT, "copper_bench", 1, 163);
        check(TrialRecipe.PICKAXE, 2, Bench.COPPER, "copper_pickaxe", 1, 285);
        assertEquals(11, TrialRecipe.TUTORIAL.size());
    }

    @Test
    public void eachLogMatchesOnlyItsOwnBatchWithIndependentStationTime() {
        for (int wood = 0; wood < 4; wood++) {
            for (int slot = 0; slot < 9; slot++) {
                Stack[] cells = new Stack[9];
                cells[slot] = new Stack("item:log", wood, 6, 0);
                Grid grid = new Grid(3, 3, Arrays.asList(cells));
                TrialRecipe entry = TrialRecipe.match(grid);
                check(entry, 783 + wood, Bench.FLINT, "planks", 4, 41);
                assertEquals(wood, entry.outputSubtype);
                assertEquals(
                    38,
                    entry.observe(Bench.COPPER, grid, 0, true, false, 0)
                        .getQuote()
                        .getTerms()
                        .getPeriodTicks());
                assertEquals(
                    Reason.STATION_REQUIRED,
                    entry.observe(Bench.HAND, grid, 0, true, false, 0)
                        .getQuote()
                        .getReason());
            }
        }
    }

    @Test
    public void changingSpeciesCannotFinishThePreviousOrderAtTheSamePrice() {
        Observation spruce = TrialRecipe.SPRUCE_PLANKS.observe(0, true, false);
        State order = CraftingSessionRules.start(CraftingSessionRules.select(spruce), false);
        for (int i = 0; i < 40; i++) order = CraftingSessionRules.tick(order, spruce, true, true, true);
        assertEquals(40, order.getElapsedTicks());
        TrialRecipe birch = TrialRecipe.BIRCH_PLANKS;
        Observation changed = birch.observe(Bench.FLINT, birch.grid, 0, true, false, 1);
        State reset = CraftingSessionRules.tick(order, changed, true, true, true);
        assertEquals(ResetReason.RESULT_CHANGED, reset.getResetReason());
        assertEquals(0, reset.getElapsedTicks());
        assertEquals(
            CraftingSessionRules.Status.FINISHABLE,
            CraftingSessionRules.tick(order, spruce, true, true, true)
                .getStatus());
    }

    @Test
    public void vanillaAxisBitsAndNonOakBenchInputsDoNotMatch() {
        Stack[] cells = new Stack[9];
        cells[4] = new Stack("item:log", 4, 1, 0);
        assertNull(TrialRecipe.match(new Grid(3, 3, Arrays.asList(cells))));
        cells[1] = new Stack("item:flint_knife", 0, 1, 0);
        cells[4] = new Stack("item:log", 2, 1, 0);
        assertNull(TrialRecipe.match(new Grid(3, 3, Arrays.asList(cells))));
    }

    @Test
    public void materialCountsAndBlankCellsFollowTheCutDownRecipeBook() {
        assertEquals(Integer.valueOf(4), TrialRecipe.FLINT.costs.get("flint_fragment"));
        assertEquals(Integer.valueOf(1), TrialRecipe.SINEW.costs.get("leather"));
        assertEquals(3, TrialRecipe.KNIFE.costs.size());
        assertNull(
            TrialRecipe.KNIFE.grid.getCells()
                .get(3));
        assertEquals(Integer.valueOf(1), TrialRecipe.FLINT_BENCH.costs.get("flint_knife"));
        assertEquals(Integer.valueOf(1), TrialRecipe.FLINT_BENCH.costs.get("log"));
        assertEquals(Integer.valueOf(1), TrialRecipe.PLANKS.costs.get("log"));
        for (String id : new String[] { "copper_ingot", "leather", "stick", "planks" }) {
            assertEquals(Integer.valueOf(1), TrialRecipe.COPPER_BENCH.costs.get(id));
        }
        assertEquals(Integer.valueOf(2), TrialRecipe.PICKAXE.costs.get("stick"));
        assertEquals(Integer.valueOf(3), TrialRecipe.PICKAXE.costs.get("copper_ingot"));
        assertEquals(3, TrialRecipe.PICKAXE.grid.getWidth());
        assertEquals(3, TrialRecipe.PICKAXE.grid.getHeight());
        for (int index : new int[] { 3, 5, 6, 8 }) assertNull(
            TrialRecipe.PICKAXE.grid.getCells()
                .get(index));
    }

    @Test
    public void lowerBenchCanUpgradeButCannotMakeCopperPickaxe() {
        TrialRecipe pickaxe = TrialRecipe.PICKAXE;
        Quote flint = pickaxe.observe(Bench.FLINT, pickaxe.grid, 0, true, false, 2)
            .getQuote();
        assertEquals(
            pickaxe.recipe,
            flint.getMatch()
                .getRecipe());
        assertEquals(Reason.STATION_MATERIAL_LOW, flint.getReason());
        assertNull(flint.getTerms());
        assertEquals(
            Reason.STATION_REQUIRED,
            pickaxe.observe(Bench.HAND, pickaxe.grid, 0, true, false, 3)
                .getQuote()
                .getReason());
        assertTrue(
            TrialRecipe.COPPER_BENCH.observe(0, true, false)
                .getQuote()
                .canStart());
    }

    @Test
    public void webBlocksTheOrderAndEnergyGatesTheClock() {
        for (TrialRecipe entry : TrialRecipe.ALL) {
            assertEquals(
                Reason.UPPER_BODY_IN_WEB,
                entry.observe(0, true, true)
                    .getQuote()
                    .getReason());
            assertFalse(
                entry.observe(0, false, false)
                    .getQuote()
                    .canAdvance());
            assertTrue(
                entry.observe(0, true, false)
                    .getQuote()
                    .canAdvance());
        }
        assertEquals(
            49,
            TrialRecipe.SINEW.observe(40, true, false)
                .getQuote()
                .getTerms()
                .getPeriodTicks());
    }

    @Test
    public void patternsAllowTranslationAndHorizontalMirroringButNotRotationOrExtraCells() {
        Grid mirrored = layout(null, null, null, null, "sinew", "flint", null, null, "stick");
        assertEquals(TrialRecipe.KNIFE, TrialRecipe.match(mirrored));
        Quote quote = TrialRecipe.KNIFE.observe(Bench.HAND, mirrored, 0, true, false, 17)
            .getQuote();
        assertEquals(
            Arrays.asList(4, 5, 8),
            quote.getMatch()
                .getMatchedInputSlots());
        assertEquals(
            75,
            quote.getTerms()
                .getPeriodTicks());
        assertNull(TrialRecipe.match(layout("stick", "flint", null, null, "sinew", null, null, null, null)));
        assertNull(TrialRecipe.match(layout(null, null, null, null, "sinew", "flint", null, "stick", "stick")));
    }

    @Test
    public void ingredientsMustOccupySeparateCellsToPreviewAResult() {
        Stack[] cells = new Stack[9];
        cells[4] = new Stack("item:flint_fragment", 0, 4, 0);
        assertNull(TrialRecipe.match(new Grid(3, 3, Arrays.asList(cells))));
        Grid fragments = layout(
            "flint_fragment",
            "flint_fragment",
            null,
            "flint_fragment",
            "flint_fragment",
            null,
            null,
            null,
            null);
        assertEquals(TrialRecipe.FLINT, TrialRecipe.match(fragments));
        assertNull(TrialRecipe.match(null));
        Grid pick = layout("copper_ingot", "copper_ingot", "copper_ingot", null, "stick", null, null, "stick", null);
        assertEquals(TrialRecipe.PICKAXE, TrialRecipe.match(pick));
    }

    @Test
    public void everyTrialPatternPreviewsBeforeCheckingTheActualStation() {
        for (TrialRecipe entry : TrialRecipe.ALL) {
            assertEquals(entry, TrialRecipe.match(entry.grid));
            for (Bench bench : Bench.values()) {
                Quote quote = entry.observe(bench, entry.grid, 0, true, false, 0)
                    .getQuote();
                assertEquals(
                    entry.recipe,
                    quote.getMatch()
                        .getRecipe());
                assertEquals(bench.durability >= entry.bench.durability, quote.canStart());
            }
        }
        Grid leather = layout(null, null, null, null, null, null, null, null, "leather");
        assertEquals(TrialRecipe.SINEW, TrialRecipe.match(leather));
        assertEquals(
            41,
            TrialRecipe.SINEW.observe(Bench.COPPER, leather, 0, true, false, 0)
                .getQuote()
                .getTerms()
                .getPeriodTicks());
        TrialRecipe upgrade = TrialRecipe.COPPER_BENCH;
        assertEquals(
            150,
            upgrade.observe(Bench.COPPER, upgrade.grid, 0, true, false, 0)
                .getQuote()
                .getTerms()
                .getPeriodTicks());
    }

    private static Grid layout(String... cells) {
        Stack[] stacks = new Stack[9];
        for (int i = 0; i < 9; i++) {
            if (cells[i] != null) stacks[i] = new Stack("item:" + cells[i], 0, 1, 0);
        }
        return new Grid(3, 3, Arrays.asList(stacks));
    }

    private static void check(TrialRecipe entry, int number, Bench bench, String output, int count, int period) {
        Quote quote = entry.observe(0, true, false)
            .getQuote();
        assertEquals(Reason.READY, quote.getReason());
        assertEquals(bench, entry.bench);
        assertEquals(
            number,
            quote.getMatch()
                .getRecipe()
                .getMatchOrder());
        assertEquals(
            "item:" + output,
            quote.getMatch()
                .getRecipe()
                .getOutputId());
        assertEquals(
            count,
            quote.getMatch()
                .getRecipe()
                .getOutputCount());
        assertEquals(
            period,
            quote.getTerms()
                .getPeriodTicks());
        assertEquals(
            0,
            quote.getTerms()
                .getXpCost());
    }
}
