package com.github.limingzxc.mitenewera.crafting.trial;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;

import org.junit.Test;

import com.github.limingzxc.mitenewera.crafting.CraftingRecipe.Stack;
import com.github.limingzxc.mitenewera.crafting.OrderedCraftingRules.Grid;
import com.github.limingzxc.mitenewera.crafting.trial.TrialRecipe.Bench;

public class MaterialRecipeTest {

    private static final String[] METALS = { "copper", "silver", "gold", "iron", "mithril", "adamantium",
        "ancient_metal" };

    @Test
    public void allMetalRowsMatchTheirInputsAndIndependentTiers() {
        int[] tiers = { 4, 4, 4, 8, 64, 256, 16 };
        int[] grades = { 1, 1, 1, 4, 16, 64, 8 };
        int[] upgrades = { 598, 602, 606, 610, 618, 622, 614 };
        for (int i = 0; i < METALS.length; i++) {
            String key = METALS[i];
            String ingot = key + "_ingot", nugget = key + "_nugget", chain = key + "_chain", block = key + "_block";
            int tier = tiers[i];
            check(103 + i, nugget, 9, tier, null, null, null, null, ingot);
            check(110 + i, ingot, 1, 0, square(nugget));
            check(127 + i, chain, 1, tier, null, nugget, null, nugget, null, nugget, null, nugget);
            check(150 + i, nugget, 4, tier, chain);
            check(278 + i * 2, block, 1, tier, square(ingot));
            check(279 + i * 2, ingot, 9, 0, block);
            check(upgrades[i], key + "_bench", 1, grades[i], ingot, "leather", null, "stick", "planks");
        }
        assertEquals(70, TrialRecipe.ALL.size());
        assertThrows(UnsupportedOperationException.class, TrialRecipe.ALL::clear);
    }

    @Test
    public void shardsAndFlintUseTheirOwnRatios() {
        String[] pieces = { "emerald_shard", "diamond_shard", "quartz_shard", "glass_shard", "obsidian_fragment" };
        String[] whole = { "emerald", "diamond", "quartz", "glass_pane", "obsidian" };
        for (int i = 0; i < pieces.length; i++) {
            check(117 + i, whole[i], 1, 0, square(pieces[i]));
            check(122 + i, pieces[i], 9, 0, null, null, null, null, null, null, null, null, whole[i]);
        }
        check(307, "flint_fragment", 4, 0, "flint");
    }

    @Test
    public void partialMixedAndStackedInputsCannotCompress() {
        String[] parts = square("iron_nugget");
        parts[4] = null;
        assertNull(TrialRecipe.match(grid(parts)));
        parts[4] = "gold_nugget";
        assertNull(TrialRecipe.match(grid(parts)));
        assertNull(
            TrialRecipe
                .match(grid("iron_nugget", null, "iron_nugget", null, null, null, "iron_nugget", null, "iron_nugget")));
        assertNull(
            TrialRecipe.match(new Grid(1, 1, Collections.singletonList(new Stack("item:iron_nugget", 0, 9, 0)))));
        assertNull(TrialRecipe.match(grid("gold_ingot", "silver_ingot")));
    }

    @Test
    public void componentCostAndBonusesUseTheActualStation() {
        TrialRecipe copper = TrialRecipe.match(grid("copper_ingot"));
        assertEquals(400f, copper.recipe.getUnmodifiedDifficulty(), 0f);
        assertEquals(150, period(copper, Bench.SILVER, 0));
        assertEquals(115, period(copper, Bench.ADAMANTIUM, 0));
        TrialRecipe iron = TrialRecipe.match(grid(square("iron_nugget")));
        float sum = 0;
        for (int i = 0; i < 9; i++) sum += 800f / 9f;
        assertEquals(sum, iron.recipe.getUnmodifiedDifficulty(), 0f);
        assertEquals(period(iron, Bench.FLINT, 0), period(iron, Bench.ADAMANTIUM, 0));
        TrialRecipe split = TrialRecipe.match(grid("glass_pane"));
        assertEquals(50, period(split, Bench.HAND, 0));
        assertEquals(41, period(split, Bench.IRON, 0));
    }

    @Test
    public void longOrdersSurviveSignedWindowPropertiesAndReset() {
        TrialRecipe block = TrialRecipe.match(grid("adamantium_block"));
        int ticks = period(block, Bench.HAND, -800);
        assertTrue(ticks > 65535);
        int value = 0;
        for (int expected : new int[] { 32767, 32768, 65535, 65536, ticks, 0 }) {
            value = TrialContainer.mergeProgress(value, (short) expected, false);
            value = TrialContainer.mergeProgress(value, (short) (expected >>> 16), true);
            assertEquals(expected, value);
        }
    }

    private static int period(TrialRecipe entry, Bench bench, int xp) {
        return entry.observe(bench, entry.grid, xp, true, false, 0)
            .getQuote()
            .getTerms()
            .getPeriodTicks();
    }

    private static void check(int number, String result, int count, int tier, String... parts) {
        Grid grid = grid(parts);
        TrialRecipe entry = TrialRecipe.match(grid);
        assertEquals(number, entry.recipe.getMatchOrder());
        assertEquals(result, entry.result);
        assertEquals(count, entry.recipe.getOutputCount());
        assertEquals(tier == 0 ? null : Float.valueOf(tier), entry.recipe.getRequiredBenchDurability());
        for (Bench bench : Bench.values()) {
            assertEquals(
                tier <= bench.durability,
                entry.observe(bench, grid, 0, true, false, 0)
                    .getQuote()
                    .canStart());
        }
    }

    private static String[] square(String part) {
        String[] cells = new String[9];
        Arrays.fill(cells, part);
        return cells;
    }

    private static Grid grid(String... input) {
        Stack[] cells = new Stack[9];
        for (int i = 0; i < input.length; i++) {
            if (input[i] != null) cells[i] = new Stack("item:" + input[i], 0, 1, 0);
        }
        return new Grid(3, 3, Arrays.asList(cells));
    }
}
