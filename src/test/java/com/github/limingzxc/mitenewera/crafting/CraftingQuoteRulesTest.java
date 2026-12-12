package com.github.limingzxc.mitenewera.crafting;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;

import org.junit.Test;

import com.github.limingzxc.mitenewera.crafting.CraftingQuoteRules.Context;
import com.github.limingzxc.mitenewera.crafting.CraftingQuoteRules.Quote;
import com.github.limingzxc.mitenewera.crafting.CraftingQuoteRules.Reason;
import com.github.limingzxc.mitenewera.crafting.CraftingQuoteRules.Terms;
import com.github.limingzxc.mitenewera.crafting.CraftingRecipe.Ingredient;
import com.github.limingzxc.mitenewera.crafting.CraftingRecipe.Stack;
import com.github.limingzxc.mitenewera.crafting.OrderedCraftingRules.Grid;

public class CraftingQuoteRulesTest {

    @Test
    public void difficultyQualityPeriodAndRawExperienceMatchDocumentedFormulaVectors() {
        Terms fineZeroBonus = CraftingQuoteRules.calculateTerms(100f, 3, false, false, 0f, 0f);
        assertEquals(200f, fineZeroBonus.getDifficulty(), 0f);
        assertEquals(140, fineZeroBonus.getPeriodTicks());
        assertEquals(40, fineZeroBonus.getXpCost());

        Terms fineWithLevelOneBonus = CraftingQuoteRules.calculateTerms(100f, 3, false, false, .02f, 0f);
        assertEquals(137, fineWithLevelOneBonus.getPeriodTicks());
        Terms legendary = CraftingQuoteRules.calculateTerms(100f, 7, false, false, 0f, 0f);
        assertEquals(3200f, legendary.getDifficulty(), 0f);
        assertEquals(640, legendary.getXpCost());
    }

    @Test
    public void unqualifiedPoorAndAverageResultsDoNotPayManufactureXp() {
        assertEquals(
            0,
            CraftingQuoteRules.calculateTerms(100f, null, false, false, 0f, 0f)
                .getXpCost());
        assertEquals(
            0,
            CraftingQuoteRules.calculateTerms(100f, 0, false, false, 0f, 0f)
                .getXpCost());
        assertEquals(
            0,
            CraftingQuoteRules.calculateTerms(100f, 1, false, false, 0f, 0f)
                .getXpCost());
        assertEquals(
            0,
            CraftingQuoteRules.calculateTerms(100f, 2, false, false, 0f, 0f)
                .getXpCost());
        assertEquals(
            0,
            CraftingQuoteRules.calculateTerms(100f, 3, true, false, 0f, 0f)
                .getXpCost());
    }

    @Test
    public void clumsinessDoublesBasePeriodBeforeBonusesAndDoublesXpCost() {
        Terms terms = CraftingQuoteRules.calculateTerms(100f, 3, false, true, .02f, 0f);
        assertEquals(274, terms.getPeriodTicks());
        assertEquals(80, terms.getXpCost());
    }

    @Test
    public void minimumPeriodIsTwentyFiveEvenWithLargeBonuses() {
        Terms terms = CraftingQuoteRules.calculateTerms(1f, null, false, false, 99f, .7f);
        assertEquals(25, terms.getBaseTicks());
        assertEquals(25, terms.getPeriodTicks());
    }

    @Test
    public void difficultyIsNotReducedBelowAverageQuality() {
        Terms terms = CraftingQuoteRules.calculateTerms(100f, 1, false, false, 0f, 0f);
        assertEquals(100f, terms.getDifficulty(), 0f);
        assertEquals(100, terms.getBaseTicks());
    }

    @Test
    public void invalidQualityDifficultyBonusesAndUnrepresentableTermsFailExplicitly() {
        assertThrows(
            IllegalArgumentException.class,
            () -> CraftingQuoteRules.calculateTerms(-1f, 3, false, false, 0f, 0f));
        assertThrows(
            IllegalArgumentException.class,
            () -> CraftingQuoteRules.calculateTerms(Float.NaN, 3, false, false, 0f, 0f));
        assertThrows(
            IllegalArgumentException.class,
            () -> CraftingQuoteRules.calculateTerms(10f, 8, false, false, 0f, 0f));
        assertThrows(
            IllegalArgumentException.class,
            () -> CraftingQuoteRules.calculateTerms(10f, 2, false, false, -1f, 0f));
        assertThrows(
            ArithmeticException.class,
            () -> CraftingQuoteRules.calculateTerms(Float.MAX_VALUE, 7, false, false, 0f, 0f));
    }

    @Test
    public void structureThenMaterialStationWebQualitySkillXpAndEnergyCheckInOrder() {
        CraftingRecipe recipe = recipe("eligibility", 0, 3, 100f, 1f, new int[] { 4 }, false, false);
        OrderedCraftingRules rules = rules(recipe);
        Grid grid = grid(new Stack("item:copper_ingot", 0, 1, 0));
        assertEquals(
            Reason.STATION_REQUIRED,
            rules.quote(grid, context(0, true, false, 0f, 0f, false, false, 0), 3)
                .getReason());
        assertEquals(
            Reason.STATION_MATERIAL_LOW,
            rules.quote(grid, context(0, true, true, .8f, .3f, false, false, 0), 3)
                .getReason());
        assertEquals(
            Reason.UPPER_BODY_IN_WEB,
            rules.quote(grid, context(0, true, true, 2f, .3f, true, false, 4), 3)
                .getReason());
        assertEquals(
            Reason.QUALITY_UNSUPPORTED,
            rules.quote(grid, context(0, true, true, 2f, .3f, false, false, 4), 4)
                .getReason());
        assertEquals(
            Reason.QUALITY_SKILL_POLICY_REQUIRED,
            rules.quote(grid, context(0, true, true, 2f, .3f, false, true, 0), 3)
                .getReason());
        assertEquals(
            Reason.EXPERIENCE_LOW,
            rules.quote(grid, context(39, true, true, 2f, .3f, false, true, 4), 3)
                .getReason());
        Quote paused = rules.quote(grid, context(40, false, true, 2f, .3f, false, true, 4), 3);
        assertTrue(paused.canStart());
        assertFalse(paused.canAdvance());
        assertTrue(
            rules.quote(grid, context(40, true, true, 2f, .3f, false, true, 4), 3)
                .canStart());
        assertFalse(CraftingQuoteRules.mayAdvance(false, true));
        assertFalse(CraftingQuoteRules.mayAdvance(true, false));
        assertTrue(CraftingQuoteRules.mayAdvance(true, true));
    }

    @Test
    public void skillRequirementAllowsAnyFullySatisfiedAlternative() {
        CraftingRecipe recipe = recipe("skill_alternatives", 0, 3, 10f, null, new int[] { 3, 12 }, false, false);
        OrderedCraftingRules rules = rules(recipe);
        assertEquals(
            Reason.QUALITY_SKILL_POLICY_REQUIRED,
            rules
                .quote(
                    grid(new Stack("item:copper_ingot", 0, 1, 0)),
                    context(100, true, false, 0f, 0f, false, true, 1),
                    3)
                .getReason());
        assertTrue(
            rules
                .quote(
                    grid(new Stack("item:copper_ingot", 0, 1, 0)),
                    context(100, true, false, 0f, 0f, false, true, 12),
                    3)
                .canStart());
    }

    @Test
    public void unsupportedQualityAndUnresolvedSkillFallbackAreNotSilentlyGuessed() {
        CraftingRecipe noQuality = recipe("no_quality", 0, null, 100f, null, null, false, false);
        OrderedCraftingRules rules = rules(noQuality);
        assertTrue(
            rules
                .quote(
                    grid(new Stack("item:copper_ingot", 0, 1, 0)),
                    context(0, true, false, 0f, 0f, false, false, 0),
                    null)
                .canStart());
        assertEquals(
            Reason.QUALITY_UNSUPPORTED,
            rules
                .quote(
                    grid(new Stack("item:copper_ingot", 0, 1, 0)),
                    context(0, true, false, 0f, 0f, false, false, 0),
                    2)
                .getReason());

        CraftingRecipe qualitySkills = recipe("quality_skills", 0, 3, 100f, null, new int[] { 2 }, false, false);
        Quote quote = rules(qualitySkills)
            .quote(grid(new Stack("item:copper_ingot", 0, 1, 0)), context(100, true, false, 0f, 0f, false, true, 0), 3);
        assertEquals(Reason.QUALITY_SKILL_POLICY_REQUIRED, quote.getReason());
        assertNull(quote.getTerms());
    }

    @Test
    public void damagedIngredientsAndForbiddenBranchAreRejectedWithoutTerms() {
        OrderedCraftingRules damagedRules = rules(recipe("damaged", 0, null, 10f, null, null, false, false));
        Quote damaged = damagedRules.quote(
            grid(new Stack("item:copper_ingot", 0, 1, 1)),
            context(0, true, false, 0f, 0f, false, false, 0),
            null);
        assertEquals(Reason.DAMAGED_INGREDIENT, damaged.getReason());
        assertNull(damaged.getTerms());

        Quote forbidden = rules(recipe("forbidden", 0, null, 10f, null, null, false, true)).quote(
            grid(new Stack("item:copper_ingot", 0, 1, 0)),
            context(0, true, false, 0f, 0f, false, false, 0),
            null);
        assertEquals(Reason.RECIPE_FORBIDDEN, forbidden.getReason());
        assertNull(forbidden.getTerms());
    }

    @Test
    public void craftingQuoteIsReadOnlyAndNeverActsAsACommitAuthorization() {
        Grid grid = grid(new Stack("item:copper_ingot", 0, 7, 0));
        Quote quote = rules(recipe("read_only", 0, null, 10f, null, null, false, false))
            .quote(grid, context(100, true, false, 0f, 0f, false, false, 0), null);
        assertTrue(quote.canStart());
        assertEquals(
            0,
            quote.getTerms()
                .getXpCost());
        assertEquals(
            7,
            grid.getCells()
                .get(0)
                .getCount());
        assertEquals(
            10f,
            quote.getTerms()
                .getDifficulty(),
            0f);
    }

    @Test
    public void minimumRawXpExactlyPaysFeeButOneLessFails() {
        OrderedCraftingRules rules = rules(recipe("xp", 0, 3, 100f, null, null, false, false));
        Grid grid = grid(new Stack("item:copper_ingot", 0, 1, 0));
        assertEquals(
            Reason.EXPERIENCE_LOW,
            rules.quote(grid, context(39, true, false, 0f, 0f, false, false, 0), 3)
                .getReason());
        assertTrue(
            rules.quote(grid, context(40, true, false, 0f, 0f, false, false, 0), 3)
                .canStart());
    }

    @Test
    public void unknownOrderIdsRecipeFieldsAndCapabilityRangesCannotBeImplicit() {
        assertThrows(
            IllegalArgumentException.class,
            () -> new OrderedCraftingRules(
                Arrays.asList(
                    recipe("first", 0, null, 10f, null, null, false, false),
                    recipe("second", 0, null, 10f, null, null, false, false))));
        assertThrows(
            IllegalArgumentException.class,
            () -> recipe("empty_skillset", 0, null, 10f, null, new int[0], false, false));
        assertThrows(
            IllegalArgumentException.class,
            () -> new Context(0, 4, 3, true, false, false, 0f, 0f, 0f, false, false, 0));
        assertThrows(
            IllegalArgumentException.class,
            () -> new Context(0, 0, 3, true, false, false, .2f, 0f, 0f, false, false, 0));
    }

    private static CraftingRecipe recipe(String id, int order, Integer maxQuality, float difficulty, Float bench,
        int[] skills, boolean xpExempt, boolean forbidden) {
        return new CraftingRecipe(
            "recipe:" + id,
            order,
            Collections.singletonList("synthetic-fixture:D01-01"),
            1,
            1,
            Collections.singletonList(new Ingredient("item:copper_ingot", 0)),
            true,
            "item:copper_nugget",
            9,
            difficulty,
            maxQuality,
            bench,
            skills,
            xpExempt,
            forbidden);
    }

    private static OrderedCraftingRules rules(CraftingRecipe recipe) {
        return new OrderedCraftingRules(Collections.singletonList(recipe));
    }

    private static Grid grid(Stack stack) {
        return new Grid(1, 1, Collections.singletonList(stack));
    }

    private static Context context(int xp, boolean energy, boolean bench, float durability, float benchBonus,
        boolean web, boolean skillsEnabled, int skills) {
        return new Context(xp, 0, 7, energy, web, bench, durability, 0f, benchBonus, false, skillsEnabled, skills);
    }
}
