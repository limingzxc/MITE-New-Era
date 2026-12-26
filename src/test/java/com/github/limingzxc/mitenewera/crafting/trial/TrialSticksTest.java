package com.github.limingzxc.mitenewera.crafting.trial;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;

import org.junit.Test;

import com.github.limingzxc.mitenewera.crafting.CraftingQuoteRules.Quote;
import com.github.limingzxc.mitenewera.crafting.CraftingRecipe.Stack;
import com.github.limingzxc.mitenewera.crafting.OrderedCraftingRules.Grid;
import com.github.limingzxc.mitenewera.crafting.trial.TrialRecipe.Bench;

/** CRAFT-005 / 787. Mixed woods and D0 = 50 are provisional camp choices. */
public class TrialSticksTest {

    @Test
    public void anyPairOfCampWoodsFitsEachVerticalPosition() {
        for (int upper = 0; upper < 4; upper++) {
            for (int lower = 0; lower < 4; lower++) {
                for (int top = 0; top < 6; top++) {
                    Stack[] cells = new Stack[9];
                    cells[top] = planks(upper);
                    cells[top + 3] = planks(lower);
                    Grid grid = new Grid(3, 3, Arrays.asList(cells));
                    TrialRecipe recipe = TrialRecipe.match(grid);
                    assertNotNull("No stick recipe for " + upper + "/" + lower + " at " + top, recipe);
                    assertEquals(787, recipe.recipe.getMatchOrder());
                    assertEquals("item:stick", recipe.recipe.getOutputId());
                    assertEquals(4, recipe.recipe.getOutputCount());
                    assertEquals(0, recipe.outputSubtype);
                    assertNull(recipe.recipe.getRequiredBenchDurability());
                    assertEquals(50f, recipe.recipe.getUnmodifiedDifficulty(), 0f);
                    for (Bench bench : Bench.values()) {
                        Quote quote = recipe.observe(bench, grid, 0, true, false, 1)
                            .getQuote();
                        assertTrue(quote.canStart() && quote.canAdvance());
                        assertEquals(
                            Arrays.asList(top, top + 3),
                            quote.getMatch()
                                .getMatchedInputSlots());
                        assertEquals(
                            bench == Bench.HAND ? 50 : 41,
                            quote.getTerms()
                                .getPeriodTicks());
                        assertEquals(
                            0,
                            quote.getTerms()
                                .getXpCost());
                    }
                }
            }
        }
    }

    @Test
    public void aStackCannotFillTwoCellsOrSubstituteForAColumn() {
        Stack[] cells = new Stack[9];
        cells[0] = planks(0);
        assertNull(TrialRecipe.match(new Grid(3, 3, Arrays.asList(cells))));
        for (int other : new int[] { 1, 4, 6 }) {
            cells[other] = planks(1);
            assertNull(TrialRecipe.match(new Grid(3, 3, Arrays.asList(cells))));
            cells[other] = null;
        }
        cells[3] = planks(2);
        cells[6] = planks(3);
        assertNull(TrialRecipe.match(new Grid(3, 3, Arrays.asList(cells))));
    }

    @Test
    public void wildcardDoesNotAdmitUnmappedWoodInEitherSlot() {
        for (int wood : new int[] { 4, 5, 6, 32766 }) {
            assertNull(TrialRecipe.match(new Grid(1, 2, Arrays.asList(planks(wood), planks(0)))));
            assertNull(TrialRecipe.match(new Grid(1, 2, Arrays.asList(planks(1), planks(wood)))));
        }
    }

    @Test
    public void copperUpgradeStillRequiresOak() {
        Stack[] cells = new Stack[9];
        cells[0] = new Stack("item:copper_ingot", 0, 1, 0);
        cells[1] = new Stack("item:leather", 0, 1, 0);
        cells[3] = new Stack("item:stick", 0, 1, 0);
        cells[4] = planks(0);
        assertEquals(TrialRecipe.COPPER_BENCH, TrialRecipe.match(new Grid(3, 3, Arrays.asList(cells))));
        for (int wood = 1; wood < 4; wood++) {
            cells[4] = planks(wood);
            assertNull(TrialRecipe.match(new Grid(3, 3, Arrays.asList(cells))));
        }
    }

    private static Stack planks(int wood) {
        return new Stack("item:planks", wood, 5, 0);
    }
}
