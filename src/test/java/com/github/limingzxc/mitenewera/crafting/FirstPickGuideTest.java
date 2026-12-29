package com.github.limingzxc.mitenewera.crafting;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import com.github.limingzxc.mitenewera.crafting.CraftingRecipe.Ingredient;
import com.github.limingzxc.mitenewera.crafting.CraftingRecipe.Stack;
import com.github.limingzxc.mitenewera.crafting.OrderedCraftingRules.Grid;

public final class FirstPickGuideTest {

    @Test
    public void displayedCellsMatchOneAffordableRecipeAtTheStatedStation() {
        int[] recipes = { 305, 491, 300, 312, 503, 448, 54, 319, 2 };
        int[] stations = { -1, -1, -1, -1, 0, -1, 0, 0, 4 };
        int[] amounts = { 1, 4, 1, 1, 4, 4, 1, 1, 1 };
        assertEquals(recipes.length, FirstPickGuide.values().length);
        for (FirstPickGuide step : FirstPickGuide.values()) {
            int i = step.ordinal();
            CraftingRecipe recipe = step.recipe;
            assertEquals(recipes[i], recipe.getMatchOrder());
            assertEquals(amounts[i], recipe.getOutputCount());
            int bench = stations[i];
            assertEquals(
                bench < 0 ? FirstPickGuide.Station.PERSONAL
                    : bench == 0 ? FirstPickGuide.Station.FLINT : FirstPickGuide.Station.COPPER,
                step.station);
            int n = step.gridSize();
            List<Stack> cells = new ArrayList<>();
            for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
                Ingredient part = step.cell(x, y);
                cells.add(
                    part == null ? null
                        : new Stack(
                            part.getItemId(),
                            part.getSubtype() == CraftingRecipe.WILDCARD_SUBTYPE ? 0 : part.getSubtype(),
                            1,
                            0));
            }
            Grid grid = new Grid(n, n, cells);
            Integer grade = recipe.getMaximumQuality() == null ? null : Integer.valueOf(2);
            CraftingQuoteRules.Quote quote = EarlyRecipes.INSTANCE.rules()
                .quote(grid, EarlyRecipes.context(recipe, bench, 0, 0, true, false), grade);
            assertSame(
                recipe,
                quote.getMatch()
                    .getRecipe());
            assertTrue(quote.canAdvance());
            assertEquals(
                0,
                quote.getTerms()
                    .getXpCost());
            if (bench >= 0 && recipe.getRequiredBenchDurability() != null) {
                assertFalse(
                    EarlyRecipes.INSTANCE.rules()
                        .quote(grid, EarlyRecipes.context(recipe, bench == 4 ? 0 : -1, 0, 0, true, false), grade)
                        .canStart());
            }
        }
    }

    @Test(expected = IndexOutOfBoundsException.class)
    public void personalGridHasNoThirdColumn() {
        FirstPickGuide.HATCHET.cell(2, 0);
    }

    @Test
    public void emptyCellsAndCopperCost() {
        assertNull(FirstPickGuide.PICK.cell(0, 1));
        assertNull(FirstPickGuide.PICK.cell(2, 2));
        assertEquals(
            EarlyRecipes.STICK,
            FirstPickGuide.PICK.cell(1, 2)
                .getItemId());
        int ingots = 0;
        for (FirstPickGuide step : FirstPickGuide.values())
            for (Ingredient part : step.recipe.getIngredients()) if (part != null && part.getItemId()
                .equals(EarlyRecipes.INGOT)) ingots++;
        assertEquals(4, ingots);
        assertEquals(
            36,
            ingots * FirstPickGuide.INGOT.recipe.getIngredients()
                .size());
    }
}
