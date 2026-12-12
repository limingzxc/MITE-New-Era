package com.github.limingzxc.mitenewera.crafting;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import com.github.limingzxc.mitenewera.crafting.CraftingQuoteRules.Context;
import com.github.limingzxc.mitenewera.crafting.CraftingQuoteRules.Quote;
import com.github.limingzxc.mitenewera.crafting.CraftingQuoteRules.Reason;
import com.github.limingzxc.mitenewera.crafting.CraftingRecipe.Ingredient;
import com.github.limingzxc.mitenewera.crafting.CraftingRecipe.Stack;
import com.github.limingzxc.mitenewera.crafting.OrderedCraftingRules.Grid;
import com.github.limingzxc.mitenewera.crafting.OrderedCraftingRules.Match;

/** Synthetic recipe fixtures, never claimed as imported final R196 registration witnesses. */
public class OrderedCraftingRulesTest {

    private static final Ingredient COPPER = new Ingredient("item:copper_ingot", 0);
    private static final Ingredient ANY_WOOD = new Ingredient("item:wood", CraftingRecipe.WILDCARD_SUBTYPE);

    @Test
    public void explicitMatchOrderWinsOverInputListAndLexicalIdOrder() {
        CraftingRecipe later = single("aaa", 20, false);
        CraftingRecipe earlier = single("zzz", 10, false);
        OrderedCraftingRules rules = new OrderedCraftingRules(Arrays.asList(later, earlier));
        assertEquals(
            "recipe:zzz",
            rules.firstMatch(grid(1, 1, copper(8, 0)))
                .getRecipe()
                .getId());
        assertEquals(
            "recipe:zzz",
            rules.getRecipes()
                .get(0)
                .getId());
    }

    @Test
    public void firstMatchingButForbiddenRecipeCannotExposeLaterPermittedRecipe() {
        OrderedCraftingRules rules = new OrderedCraftingRules(
            Arrays.asList(single("first", 0, true), single("next", 1, false)));
        Quote quote = rules.quote(grid(1, 1, copper(8, 0)), context(), null);
        assertEquals(Reason.RECIPE_FORBIDDEN, quote.getReason());
        assertEquals(
            "recipe:first",
            quote.getMatch()
                .getRecipe()
                .getId());
        assertFalse(quote.canStart());
        assertNull(quote.getTerms());
    }

    @Test
    public void noStructuralMatchProducesNoRecipeAndNoTerms() {
        Quote quote = new OrderedCraftingRules(Collections.singletonList(single("one", 0, false)))
            .quote(grid(1, 1, new Stack("item:wood", 0, 1, 0)), context(), null);
        assertEquals(Reason.NO_RECIPE, quote.getReason());
        assertNull(quote.getMatch());
        assertNull(quote.getTerms());
    }

    @Test
    public void shapedPatternCanTranslateAndMirrorWithoutAllowingExtraOccupiedCells() {
        CraftingRecipe recipe = fixture("shape", 0, 2, 1, Arrays.asList(COPPER, ANY_WOOD), true);
        OrderedCraftingRules rules = new OrderedCraftingRules(Collections.singletonList(recipe));
        assertNotNull(
            rules.firstMatch(grid(3, 2, null, null, null, null, new Stack("item:wood", 3, 2, 0), copper(2, 0))));
        assertNotNull(
            rules.firstMatch(grid(3, 2, null, null, null, copper(2, 0), new Stack("item:wood", 3, 2, 0), null)));
        assertNull(
            rules
                .firstMatch(grid(3, 2, copper(1, 0), null, null, null, new Stack("item:wood", 3, 2, 0), copper(2, 0))));
    }

    @Test
    public void declaredThreeWidePatternWithSpacesDoesNotFitTwoByTwoGrid() {
        CraftingRecipe recipe = fixture("boots_width_fixture", 0, 3, 1, Arrays.asList(COPPER, null, COPPER), true);
        OrderedCraftingRules rules = new OrderedCraftingRules(Collections.singletonList(recipe));
        assertNull(rules.firstMatch(grid(2, 2, copper(1, 0), copper(1, 0), null, null)));
        assertNotNull(rules.firstMatch(grid(3, 1, copper(1, 0), null, copper(1, 0))));
    }

    @Test
    public void subtypeWildcardAndExactSubtypesRemainDifferent() {
        CraftingRecipe exact = fixture(
            "exact",
            0,
            1,
            1,
            Collections.singletonList(new Ingredient("item:wood", 2)),
            true);
        CraftingRecipe wildcard = fixture("wildcard", 1, 1, 1, Collections.singletonList(ANY_WOOD), true);
        OrderedCraftingRules rules = new OrderedCraftingRules(Arrays.asList(wildcard, exact));
        assertEquals(
            "recipe:exact",
            rules.firstMatch(grid(1, 1, new Stack("item:wood", 2, 1, 0)))
                .getRecipe()
                .getId());
        assertEquals(
            "recipe:wildcard",
            rules.firstMatch(grid(1, 1, new Stack("item:wood", 3, 1, 0)))
                .getRecipe()
                .getId());
    }

    @Test
    public void shapelessUsesOccupiedCellsRatherThanTotalStackCount() {
        CraftingRecipe recipe = fixture("pair", 0, 2, 1, Arrays.asList(COPPER, COPPER), false);
        OrderedCraftingRules rules = new OrderedCraftingRules(Collections.singletonList(recipe));
        assertNull(rules.firstMatch(grid(2, 1, copper(64, 0), null)));
        assertNotNull(rules.firstMatch(grid(2, 1, copper(1, 0), copper(63, 0))));
    }

    @Test
    public void shapelessRecipeCanContainMoreThanOneRowsIngredients() {
        CraftingRecipe recipe = fixture(
            "six_items",
            0,
            3,
            2,
            Arrays.asList(COPPER, COPPER, COPPER, ANY_WOOD, ANY_WOOD, ANY_WOOD),
            false);
        Grid grid = grid(
            3,
            3,
            copper(1, 0),
            new Stack("item:wood", 0, 1, 0),
            copper(1, 0),
            copper(1, 0),
            new Stack("item:wood", 1, 1, 0),
            new Stack("item:wood", 2, 1, 0),
            null,
            null,
            null);
        assertNotNull(new OrderedCraftingRules(Collections.singletonList(recipe)).firstMatch(grid));
    }

    @Test
    public void shapelessPreservesOrdinaryWildcardScanRemovalOrder() {
        CraftingRecipe recipe = fixture(
            "ordered_wildcard",
            0,
            2,
            1,
            Arrays.asList(ANY_WOOD, new Ingredient("item:wood", 0)),
            false);
        OrderedCraftingRules rules = new OrderedCraftingRules(Collections.singletonList(recipe));
        assertNull(rules.firstMatch(grid(2, 1, new Stack("item:wood", 0, 1, 0), new Stack("item:wood", 1, 1, 0))));
        assertNotNull(rules.firstMatch(grid(2, 1, new Stack("item:wood", 1, 1, 0), new Stack("item:wood", 0, 1, 0))));
    }

    @Test
    public void matchingDoesNotFilterDamagedInputsSoItCannotFallThrough() {
        OrderedCraftingRules rules = new OrderedCraftingRules(
            Arrays.asList(single("first", 0, false), single("next", 1, false)));
        Quote quote = rules.quote(grid(1, 1, copper(1, 3)), context(), null);
        assertEquals(Reason.DAMAGED_INGREDIENT, quote.getReason());
        assertEquals(
            "recipe:first",
            quote.getMatch()
                .getRecipe()
                .getId());
        assertNull(quote.getTerms());
    }

    @Test
    public void matchedSlotsAreNotAConsumptionPlanAndDoNotChangeCounts() {
        Grid grid = grid(2, 2, null, copper(8, 0), null, null);
        Match match = new OrderedCraftingRules(Collections.singletonList(single("one", 0, false))).firstMatch(grid);
        assertEquals(Collections.singletonList(1), match.getMatchedInputSlots());
        assertEquals(
            8,
            grid.getCells()
                .get(1)
                .getCount());
        assertThrows(
            UnsupportedOperationException.class,
            () -> match.getMatchedInputSlots()
                .clear());
        assertThrows(
            UnsupportedOperationException.class,
            () -> grid.getCells()
                .clear());
    }

    @Test
    public void recipeAndRegistryDefensivelyCopyCollectionsAndSkillArrays() {
        List<Ingredient> ingredients = new ArrayList<Ingredient>(Collections.singletonList(COPPER));
        List<String> sources = new ArrayList<String>(Collections.singletonList("synthetic-fixture:D01-01"));
        int[] skills = { 3, 4 };
        CraftingRecipe recipe = new CraftingRecipe(
            "recipe:copy",
            0,
            sources,
            1,
            1,
            ingredients,
            true,
            "item:copper_nugget",
            9,
            100f,
            null,
            null,
            skills,
            true,
            false);
        List<CraftingRecipe> list = new ArrayList<CraftingRecipe>(Collections.singletonList(recipe));
        OrderedCraftingRules rules = new OrderedCraftingRules(list);
        sources.clear();
        ingredients.clear();
        list.clear();
        skills[0] = 99;
        recipe.getStoredSkillsets()[0] = 55;
        assertEquals(
            1,
            rules.getRecipes()
                .size());
        assertEquals(3, recipe.getStoredSkillsets()[0]);
        assertEquals(
            1,
            recipe.getSources()
                .size());
        assertNotNull(rules.firstMatch(grid(1, 1, copper(1, 0))));
        assertThrows(
            UnsupportedOperationException.class,
            () -> rules.getRecipes()
                .clear());
    }

    @Test
    public void ambiguousRegistryAndMissingEvidenceAreRejected() {
        assertThrows(
            IllegalArgumentException.class,
            () -> new OrderedCraftingRules(Arrays.asList(single("a", 0, false), single("b", 0, false))));
        assertThrows(
            IllegalArgumentException.class,
            () -> new OrderedCraftingRules(Arrays.asList(single("a", 0, false), single("a", 1, false))));
        assertThrows(
            IllegalArgumentException.class,
            () -> new CraftingRecipe(
                "recipe:no_source",
                0,
                Collections.emptyList(),
                1,
                1,
                Collections.singletonList(COPPER),
                true,
                "item:copper_nugget",
                9,
                0f,
                null,
                null,
                null,
                false,
                false));
    }

    @Test
    public void unresolvedOrInvalidDefinitionValuesAreRejectedRatherThanDefaulted() {
        assertThrows(
            IllegalArgumentException.class,
            () -> new CraftingRecipe(
                "recipe:bad",
                0,
                Collections.singletonList("fixture"),
                1,
                1,
                Collections.singletonList(COPPER),
                true,
                "item:copper_nugget",
                9,
                Float.NaN,
                null,
                null,
                null,
                false,
                false));
        assertThrows(
            IllegalArgumentException.class,
            () -> fixture("bad", 0, 2, 1, Collections.singletonList(COPPER), true));
        assertThrows(
            IllegalArgumentException.class,
            () -> fixture("empty", 0, 1, 1, Collections.singletonList(null), true));
        assertThrows(IllegalArgumentException.class, () -> new Grid(1, 1, null));
        assertThrows(IllegalArgumentException.class, () -> new Stack("item:copper_ingot", 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new Ingredient("item:copper_ingot", -1));
    }

    @Test
    public void emptyRegistryDoesNotActivateAnyVanillaOrImportedRecipe() {
        OrderedCraftingRules rules = new OrderedCraftingRules(Collections.emptyList());
        assertTrue(
            rules.getRecipes()
                .isEmpty());
        assertNull(rules.firstMatch(grid(1, 1, copper(1, 0))));
    }

    private static CraftingRecipe fixture(String id, int order, int width, int height, List<Ingredient> ingredients,
        boolean shaped) {
        return new CraftingRecipe(
            "recipe:" + id,
            order,
            Collections.singletonList("synthetic-fixture:D01-01"),
            width,
            height,
            ingredients,
            shaped,
            "item:copper_nugget",
            9,
            100f,
            null,
            null,
            null,
            false,
            false);
    }

    private static CraftingRecipe single(String id, int order, boolean forbidden) {
        return new CraftingRecipe(
            "recipe:" + id,
            order,
            Collections.singletonList("synthetic-fixture:D01-01"),
            1,
            1,
            Collections.singletonList(COPPER),
            true,
            "item:copper_nugget",
            9,
            100f,
            null,
            null,
            null,
            false,
            forbidden);
    }

    private static Grid grid(int width, int height, Stack... cells) {
        return new Grid(width, height, Arrays.asList(cells));
    }

    private static Stack copper(int count, int damage) {
        return new Stack("item:copper_ingot", 0, count, damage);
    }

    private static Context context() {
        return new Context(40, 0, 7, true, false, false, 0f, .02f, 0f, false, false, 0);
    }
}
