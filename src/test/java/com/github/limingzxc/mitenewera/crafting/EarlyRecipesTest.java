package com.github.limingzxc.mitenewera.crafting;

import static org.junit.Assert.*;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;

import com.github.limingzxc.mitenewera.crafting.CraftingQuoteRules.Quote;
import com.github.limingzxc.mitenewera.crafting.CraftingQuoteRules.Reason;
import com.github.limingzxc.mitenewera.crafting.CraftingRecipe.Ingredient;
import com.github.limingzxc.mitenewera.crafting.CraftingRecipe.Stack;
import com.github.limingzxc.mitenewera.crafting.OrderedCraftingRules.Grid;
import com.github.limingzxc.mitenewera.crafting.OrderedCraftingRules.Match;

/** Separate R196 final-list vectors, including explicit nulls and source wildcard values. */
@RunWith(Parameterized.class)
public final class EarlyRecipesTest {

    private static final EarlyRecipes CATALOG = EarlyRecipes.INSTANCE;

    @Parameterized.Parameters(name = "R196 #{0}")
    public static List<Object[]> vectors() throws Exception {
        List<Object[]> cases = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(
            new InputStreamReader(
                EarlyRecipesTest.class.getResourceAsStream("/r196/early-recipes.txt"),
                StandardCharsets.US_ASCII))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] row = line.split(" ");
                int id = Integer.parseInt(row[0]);
                assertEquals(
                    id,
                    CATALOG.rules()
                        .getRecipes()
                        .get(cases.size())
                        .getMatchOrder());
                cases.add(new Object[] { id, row });
            }
        }
        assertEquals(52, cases.size());
        assertEquals(
            cases.size(),
            CATALOG.rules()
                .getRecipes()
                .size());
        return cases;
    }

    private final String[] row;
    private final CraftingRecipe recipe;
    private final int width;
    private final int height;
    private final Integer quality;
    private final List<Stack> inputs = new ArrayList<>();

    public EarlyRecipesTest(int id, String[] row) {
        this.row = row;
        recipe = CATALOG.at(id);
        width = "0".equals(row[8]) ? row.length - 9 : Integer.parseInt(row[8]);
        height = (row.length - 9) / width;
        quality = "-".equals(row[5]) ? null : 2;
        for (int i = 9; i < row.length; i++) {
            int meta = meta(row[i]);
            inputs.add("-".equals(row[i]) ? null : new Stack(name(row[i]), meta == 32767 ? i % 4 : meta, 1, 0));
        }
    }

    private static String name(String entry) {
        return "item:" + entry.split(":")[0];
    }

    private static int meta(String entry) {
        return entry.contains(":") ? Integer.parseInt(entry.split(":")[1]) : 0;
    }

    private Quote quote(Grid grid, int bench, boolean fed) {
        return CATALOG.rules()
            .quote(grid, EarlyRecipes.context(recipe, bench, 0, 0, fed, false), quality);
    }

    @Test
    public void finalListFactsAndOrdinaryGradeWork() {
        assertEquals("recipe:r196/" + row[0], recipe.getId());
        assertEquals(name(row[1]), recipe.getOutputId());
        assertEquals(meta(row[1]), CATALOG.subtype(recipe));
        assertEquals(Integer.parseInt(row[2]), recipe.getOutputCount());
        assertEquals(Float.parseFloat(row[3]), recipe.getUnmodifiedDifficulty(), 0);
        assertEquals("-".equals(row[4]) ? null : Float.valueOf(row[4]), recipe.getRequiredBenchDurability());
        assertEquals("-".equals(row[5]) ? null : Integer.valueOf(row[5]), recipe.getMaximumQuality());
        assertArrayEquals(
            "-".equals(row[6]) ? null
                : Arrays.stream(row[6].split(","))
                    .mapToInt(Integer::parseInt)
                    .toArray(),
            recipe.getStoredSkillsets());
        assertEquals(!"0".equals(row[8]), recipe.isShaped());
        assertEquals(width, recipe.getWidth());
        assertEquals(height, recipe.getHeight());
        assertEquals(
            inputs.size(),
            recipe.getIngredients()
                .size());
        for (int i = 0; i < inputs.size(); i++) {
            Ingredient entry = recipe.getIngredients()
                .get(i);
            if (inputs.get(i) == null) {
                assertNull(entry);
                continue;
            }
            assertEquals(name(row[9 + i]), entry.getItemId());
            assertEquals(meta(row[9 + i]), entry.getSubtype());
        }
        Grid input = new Grid(width, height, inputs);
        Quote ordinary = quote(input, 4, true);
        assertSame(
            recipe,
            ordinary.getMatch()
                .getRecipe());
        assertTrue(ordinary.canAdvance());
        assertEquals(
            Integer.parseInt(row[7]),
            ordinary.getTerms()
                .getPeriodTicks());
        assertEquals(
            0,
            ordinary.getTerms()
                .getXpCost());
        assertFalse(quote(input, 4, false).canAdvance());
        assertEquals("-".equals(row[4]) ? Reason.READY : Reason.STATION_REQUIRED, quote(input, -1, true).getReason());
        assertEquals(
            "4".equals(row[4]) ? Reason.STATION_MATERIAL_LOW : Reason.READY,
            quote(input, 0, true).getReason());
    }

    @Test
    public void offsetMirrorConsumptionAndRejectedSubstitutions() {
        List<Stack> cells = new ArrayList<>(Collections.nCopies(9, null));
        List<Integer> occupied = new ArrayList<>();
        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
            Stack stack = inputs.get(y * width + x);
            if (stack == null) continue;
            int dest = (3 - height + y) * 3 + 2 - x;
            cells.set(dest, stack);
            occupied.add(dest);
        }
        Collections.sort(occupied);
        Match match = CATALOG.rules()
            .firstMatch(new Grid(3, 3, cells));
        assertSame(recipe, match.getRecipe());
        assertEquals(occupied, match.getMatchedInputSlots());
        for (int slot : occupied) {
            Stack old = cells.get(slot);
            cells.set(slot, new Stack("item:invalid", 0, 1, 0));
            assertNull(
                CATALOG.rules()
                    .firstMatch(new Grid(3, 3, cells)));
            cells.set(slot, new Stack(old.getItemId(), old.getSubtype(), 1, 1));
            assertEquals(Reason.DAMAGED_INGREDIENT, quote(new Grid(3, 3, cells), 4, true).getReason());
            cells.set(slot, old);
        }
        if (occupied.size() < 9) {
            cells.set(cells.indexOf(null), new Stack("item:invalid", 0, 1, 0));
            assertNull(
                CATALOG.rules()
                    .firstMatch(new Grid(3, 3, cells)));
        }
    }
}
