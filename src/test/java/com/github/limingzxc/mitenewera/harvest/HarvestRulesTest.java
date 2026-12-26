package com.github.limingzxc.mitenewera.harvest;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import org.junit.Test;

import com.github.limingzxc.mitenewera.harvest.HarvestRules.Admission;
import com.github.limingzxc.mitenewera.harvest.HarvestRules.CompletionPlan;
import com.github.limingzxc.mitenewera.harvest.HarvestRules.CompletionStatus;
import com.github.limingzxc.mitenewera.harvest.HarvestRules.Modifiers;
import com.github.limingzxc.mitenewera.harvest.HarvestRules.Preview;
import com.github.limingzxc.mitenewera.harvest.HarvestRules.Target;
import com.github.limingzxc.mitenewera.harvest.HarvestRules.Tool;
import com.github.limingzxc.mitenewera.harvest.HarvestRules.UpdatePlan;

public class HarvestRulesTest {

    private static final float EPSILON = 0.000001f;

    @Test
    public void p02CategoryThenLevelSeparatesWrongCopperToolFlintAndCopperPickaxe() {
        Target ore = target(3.0f, 2, true);
        Tool copperAxe = tool("wood", 2, true, 4.0f, 1.75f, 1.0f, true);
        Tool flintPickaxeFixture = tool("rock", 2, false, 4.0f, 1.25f, 1.0f, true);
        Tool copperPickaxe = tool("rock", 2, true, 4.0f, 1.75f, 1.0f, true);
        assertEquals(Admission.WRONG_TOOL_KIND, preview(ore, copperAxe).getAdmission());
        assertEquals(Admission.HARVEST_LEVEL_LOW, preview(ore, flintPickaxeFixture).getAdmission());
        assertEquals(Admission.OPEN, preview(ore, copperPickaxe).getAdmission());
        assertEquals(0.0f, copperAxe.getStrength(ore), 0.0f);
        assertEquals(0.0f, flintPickaxeFixture.getStrength(ore), 0.0f);
        assertEquals(7.0f, copperPickaxe.getStrength(ore), 0.0f);
    }

    @Test
    public void nonmetalLevelSubtractsOnlyForNonzeroMinimum() {
        assertEquals(0, tool("rock", 0, false, 4, 1, 1, true).getHarvestLevel());
        assertEquals(1, tool("rock", 2, false, 4, 1, 1, true).getHarvestLevel());
        assertEquals(2, tool("rock", 3, false, 4, 1, 1, true).getHarvestLevel());
        assertEquals(2, tool("rock", 2, true, 4, 1, 1, true).getHarvestLevel());
    }

    @Test
    public void explicitBlockMatchSupportsContentSpecialCasesAndDefensivelyCopiesSets() {
        Set<String> blocks = new HashSet<>();
        blocks.add("block:slab");
        Tool axe = new Tool(Collections.singleton("wood"), blocks, 2, true, 2, 1.75f, 1.875f, true);
        blocks.clear();
        Target slab = new Target("block:slab", "rock", 1, 2, true, false, false, false);
        assertTrue(axe.isEffective(slab));
        assertEquals(3.5f, axe.getStrength(slab), 0.0f);
    }

    @Test
    public void ineffectiveToolFallsBackToHandOnlyForMaterialsThatAllowIt() {
        Tool axe = tool("wood", 2, true, 4, 1.75f, 1, true);
        assertEquals(1.0f, preview(target(2, 0, false), axe).getStrength(), 0.0f);
        assertEquals(0.0f, preview(target(2, 2, true), axe).getStrength(), 0.0f);
        assertEquals(Admission.WRONG_TOOL_KIND, preview(target(2, 2, true), null).getAdmission());
    }

    @Test
    public void efficiencyAppliesOnlyToToolStrengthAtLeastOne() {
        Modifiers efficient = modifiers(3, -1, -1, false, false, true, true, 0);
        Target rock = target(2, 0, false);
        Tool pickaxe = tool("rock", 2, true, 4, 1.75f, 1, true);
        assertEquals(17.0f, HarvestRules.calculateStrength(rock, pickaxe, efficient), 0.0f);
        assertEquals(1.0f, HarvestRules.calculateStrength(rock, null, efficient), 0.0f);
        Tool weak = tool("rock", 2, true, 0.5f, 1, 1, true);
        assertEquals(1.0f, HarvestRules.calculateStrength(rock, weak, efficient), 0.0f);
    }

    @Test
    public void webPenaltyDependsOnToolEffectivenessBeforePotionMultipliers() {
        Target web = new Target("block:web", "web", 1, 0, false, false, true, false);
        assertEquals(0.2f, HarvestRules.calculateStrength(web, null, normal()), 0.0f);
        Tool effective = tool("web", 0, true, 4, 1, 1, true);
        assertEquals(4.0f, HarvestRules.calculateStrength(web, effective, normal()), 0.0f);
        Modifiers haste = modifiers(0, 0, -1, false, false, true, true, 0);
        assertEquals(0.24f, HarvestRules.calculateStrength(web, null, haste), EPSILON);
    }

    @Test
    public void hasteFatigueAndLevelApplyInDocumentedFloatOrder() {
        Modifiers modifiers = modifiers(1, 1, 0, false, false, true, true, 10);
        float strength = HarvestRules.calculateStrength(target(2, 0, false), tenStrengthTool(), modifiers);
        float expected = 12.0f;
        expected *= 1.4f;
        expected *= 0.8f;
        expected *= 1.2f;
        assertEquals(Float.floatToIntBits(expected), Float.floatToIntBits(strength));
        assertEquals(16.128f, strength, 0.00001f);
    }

    @Test
    public void p03WaterAndAirEachDivideByFiveWhileAquaAffinityRemovesOnlyWaterPenalty() {
        Target target = target(2, 0, false);
        Modifiers waterAir = modifiers(0, -1, -1, true, false, false, true, 0);
        assertEquals(0.4f, HarvestRules.calculateStrength(target, tenStrengthTool(), waterAir), 0.0f);
        Modifiers affinityAir = modifiers(0, -1, -1, true, true, false, true, 0);
        assertEquals(2.0f, HarvestRules.calculateStrength(target, tenStrengthTool(), affinityAir), 0.0f);
    }

    @Test
    public void surv023PublishedCalculationVectorsIncludeNoEnergyWithoutGrantingAdmission() {
        Target target = target(2, 0, false);
        Tool tool = tenStrengthTool();
        assertEquals(5.0f / 512.0f, preview(target, tool).getCalculatedProgress(), EPSILON);
        Modifiers hungry = modifiers(0, -1, -1, false, false, true, false, 0);
        Preview hungryPreview = HarvestRules.previewSurvival(target, tool, hungry);
        assertEquals(1.0f / 512.0f, hungryPreview.getCalculatedProgress(), EPSILON);
        assertEquals(Admission.NO_FOOD_ENERGY, hungryPreview.getAdmission());
        Modifiers hungryWaterAir = modifiers(0, -1, -1, true, false, false, false, 0);
        Preview allPenalties = HarvestRules.previewSurvival(target, tool, hungryWaterAir);
        assertEquals(1.0f / 12800.0f, allPenalties.getCalculatedProgress(), EPSILON);
        assertFalse(allPenalties.isAllowed());
    }

    @Test
    public void portableFloorAppliesAfterAllPenaltiesButDoesNotBypassNoEnergyAdmission() {
        Target portable = new Target("block:portable", "rock", 2, 4, true, true, false, false);
        Modifiers penalties = modifiers(0, -1, 4, true, false, false, false, -40);
        Preview preview = HarvestRules.previewSurvival(portable, null, penalties);
        assertEquals(8.0f, preview.getStrength(), 0.0f);
        assertEquals(1.0f / 128.0f, preview.getCalculatedProgress(), 0.0f);
        assertEquals(Admission.NO_FOOD_ENERGY, preview.getAdmission());
        assertTrue(
            HarvestRules.previewSurvival(portable, null, normal())
                .isAllowed());
    }

    @Test
    public void zeroHardnessIsInstantEvenWithoutFoodOrToolAndBeforeEnvironmentModifiers() {
        Modifiers hungryWaterAir = modifiers(5, -1, 255, true, false, false, false, -40);
        Preview preview = HarvestRules.previewSurvival(target(0, 5, true), null, hungryWaterAir);
        assertEquals(1.0f, preview.getStrength(), 0.0f);
        assertEquals(1.0f, preview.getCalculatedProgress(), 0.0f);
        assertEquals(Admission.OPEN, preview.getAdmission());
    }

    @Test
    public void airAndNegativeHardnessRejectBeforeOtherAdmissionReasons() {
        Target air = new Target("block:air", "air", 0, 0, false, false, false, true);
        assertEquals(Admission.AIR, preview(air, null).getAdmission());
        assertEquals(0.0f, preview(air, null).getCalculatedProgress(), 0.0f);
        Preview unbreakable = HarvestRules
            .previewSurvival(target(-1, 2, true), null, modifiers(0, -1, -1, false, false, true, false, 0));
        assertEquals(Admission.UNBREAKABLE, unbreakable.getAdmission());
        assertEquals(0.0f, unbreakable.getCalculatedProgress(), 0.0f);
    }

    @Test
    public void zeroOrNegativeFinalStrengthCannotProgressPositiveHardness() {
        Modifiers fatigue = modifiers(0, -1, 4, false, false, true, true, 0);
        Preview preview = HarvestRules.previewSurvival(target(1, 0, false), tenStrengthTool(), fatigue);
        assertEquals(Admission.NO_STRENGTH, preview.getAdmission());
        assertEquals(0.0f, preview.getCalculatedProgress(), 0.0f);
        assertEquals(0.0f, HarvestRules.calculateProgress(target(1, 0, false), -2.0f), 0.0f);
    }

    @Test
    public void copperHardnessStraddlesOneClickThresholdBetween853And854() {
        Target copper = target(2.5f, 2, true);
        assertEquals(853f / 1280f, HarvestRules.calculateProgress(copper, 853f), .000001f);
        assertEquals(1f, HarvestRules.calculateProgress(copper, 854f), 0f);
    }

    @Test
    public void instantThresholdIsStrictAndKeepsReciprocalFloatEvaluationOrder() {
        Target target = target(3.0f / 1024.0f, 0, false);
        assertEquals(2.0f / 3.0f, HarvestRules.calculateProgress(target, 1.0f), 0.0f);
        assertEquals(1.0f, HarvestRules.calculateProgress(target, Math.nextUp(1.0f)), 0.0f);
        float below = HarvestRules.calculateProgress(target, Math.nextDown(1.0f));
        assertTrue(below > 0.0f && below < 2.0f / 3.0f);
    }

    @Test
    public void negativeLevelsReduceStrengthInsteadOfChangingContentHarvestLevel() {
        Tool copper = tool("rock", 2, true, 4, 1.75f, 1, true);
        Preview preview = HarvestRules
            .previewSurvival(target(3, 2, true), copper, modifiers(0, -1, -1, false, false, true, true, -40));
        assertEquals(Admission.OPEN, preview.getAdmission());
        assertEquals(1.4f, preview.getStrength(), EPSILON);
        assertEquals(2, copper.getHarvestLevel());
    }

    @Test
    public void updatePlansRequireSameTargetAndToolPlusAValidProgressOrOneHitBranch() {
        Preview preview = preview(target(2, 0, false), tenStrengthTool());
        UpdatePlan repeated = HarvestRules.planSurvivalUpdate(preview, true, true, true, true, false, 2);
        assertEquals(5.0f / 512.0f, repeated.getProgress(), EPSILON);
        assertEquals(0.006f, repeated.getHunger(), EPSILON);
        assertEquals(
            0.01f,
            HarvestRules.planSurvivalUpdate(preview, true, true, true, false, true, 0)
                .getHunger(),
            0.0f);
        assertEquals(
            0.0f,
            HarvestRules.planSurvivalUpdate(preview, false, true, true, true, false, 0)
                .getHunger(),
            0.0f);
        assertEquals(
            0.0f,
            HarvestRules.planSurvivalUpdate(preview, true, false, true, true, false, 0)
                .getProgress(),
            0.0f);
        assertEquals(
            0.0f,
            HarvestRules.planSurvivalUpdate(preview, true, true, false, true, false, 0)
                .getHunger(),
            0.0f);
        assertEquals(
            0.0f,
            HarvestRules.planSurvivalUpdate(preview, true, true, true, false, false, 0)
                .getHunger(),
            0.0f);
    }

    @Test
    public void int03EnergyLossStopsFutureUpdatesWithoutRefundOrCompletionSurcharge() {
        Target target = target(2, 0, false);
        Tool tool = tenStrengthTool();
        Preview first = preview(target, tool);
        float paid = 0.0f;
        for (int tick = 0; tick < 100; tick++) {
            paid += HarvestRules.planSurvivalUpdate(first, true, true, true, true, false, 0)
                .getHunger();
        }
        assertEquals(1.0f, paid, 0.00001f);
        Preview hungry = HarvestRules.previewSurvival(target, tool, modifiers(0, -1, -1, false, false, true, false, 0));
        assertEquals(
            0.0f,
            HarvestRules.planSurvivalUpdate(hungry, true, true, true, true, false, 0)
                .getHunger(),
            0.0f);
        CompletionPlan denied = HarvestRules.planCompletion(hungry, true, true, true, false);
        assertEquals(CompletionStatus.DENIED, denied.getStatus());
        assertEquals(0, denied.getRequestedItemDamage());
        assertEquals(0.0f, denied.getHunger(), 0.0f);
        assertEquals(
            0.0f,
            HarvestRules.planCompletion(first, true, true, true, false)
                .getHunger(),
            0.0f);
    }

    @Test
    public void completionRevalidatesTargetToolAndProgressBeforeReturningAnyDamage() {
        Preview preview = preview(target(2, 0, false), tenStrengthTool());
        assertCompletion(
            CompletionStatus.STALE_STATE,
            0,
            HarvestRules.planCompletion(preview, false, true, true, false));
        assertCompletion(
            CompletionStatus.STALE_STATE,
            0,
            HarvestRules.planCompletion(preview, true, false, true, false));
        assertCompletion(
            CompletionStatus.INCOMPLETE,
            0,
            HarvestRules.planCompletion(preview, true, true, false, false));
        assertCompletion(CompletionStatus.READY, 200, HarvestRules.planCompletion(preview, true, true, true, false));
    }

    @Test
    public void damageUsesInternalHardnessUnitsPositiveTruncationAndRateFloor() {
        Tool shovel = tool("rock", 2, true, 4, 1.75f, 0.5f, true);
        assertEquals(150, completedDamage(target(3, 0, false), shovel));
        assertEquals(2, completedDamage(target(0.001f, 0, false), shovel));
        Tool fractionalRate = tool("rock", 2, true, 4, 1, 2.0f / 3.0f, true);
        assertEquals(66, completedDamage(target(1, 0, false), fractionalRate));
        Tool zeroRate = tool("rock", 2, true, 4, 1, 0, true);
        assertEquals(1, completedDamage(target(1, 0, false), zeroRate));
    }

    @Test
    public void damageExemptionsIncludeCreativePortableZeroHardnessAndNondamageableTools() {
        Tool tool = tenStrengthTool();
        assertEquals(
            0,
            HarvestRules.planCompletion(preview(target(2, 0, false), tool), true, true, true, true)
                .getRequestedItemDamage());
        Target portable = new Target("block:portable", "rock", 2, 0, false, true, false, false);
        assertEquals(0, completedDamage(portable, tool));
        assertEquals(0, completedDamage(target(0, 0, false), tool));
        assertEquals(0, completedDamage(target(2, 0, false), tool("rock", 2, true, 4, 1, 1, false)));
    }

    @Test
    public void damageUsesRawToolEfficiencyRatherThanModifiedPlayerStrength() {
        Tool weak = tool("rock", 0, true, 1, 1, 1, true);
        Modifiers efficientHaste = modifiers(5, 4, -1, false, false, true, true, 200);
        Preview preview = HarvestRules.previewSurvival(target(1, 0, false), weak, efficientHaste);
        assertTrue(preview.getStrength() > 1.0f);
        assertEquals(
            0,
            HarvestRules.planCompletion(preview, true, true, true, false)
                .getRequestedItemDamage());
    }

    @Test(expected = IllegalArgumentException.class)
    public void nonfiniteHardnessCannotEnterAPlan() {
        target(Float.NaN, 0, false);
    }

    @Test(expected = IllegalArgumentException.class)
    public void unresolvedNullToolSetsAreRejectedInsteadOfInferredFromMaterialName() {
        new Tool(null, Collections.emptySet(), 2, true, 4, 1.75f, 1, true);
    }

    @Test(expected = IllegalArgumentException.class)
    public void outOfScopeModifierLevelsAreRejected() {
        modifiers(0, -1, -1, false, false, true, true, 201);
    }

    @Test(expected = ArithmeticException.class)
    public void internalDamageOverflowIsRejectedBeforeAnyCommit() {
        completedDamage(target(100000000, 0, false), tenStrengthTool());
    }

    private static Target target(float hardness, int minimumHarvestLevel, boolean requiresTool) {
        return new Target("block:fixture", "rock", hardness, minimumHarvestLevel, requiresTool, false, false, false);
    }

    private static Tool tool(String material, int minimumHarvestLevel, boolean metal, float baseEfficiency,
        float materialEfficiency, float decayRate, boolean damageable) {
        return new Tool(
            Collections.singleton(material),
            Collections.emptySet(),
            minimumHarvestLevel,
            metal,
            baseEfficiency,
            materialEfficiency,
            decayRate,
            damageable);
    }

    private static Tool tenStrengthTool() {
        return tool("rock", 2, true, 4, 2.5f, 1, true);
    }

    private static Modifiers normal() {
        return modifiers(0, -1, -1, false, false, true, true, 0);
    }

    private static Modifiers modifiers(int efficiency, int haste, int fatigue, boolean water, boolean affinity,
        boolean ground, boolean foodEnergy, int level) {
        return new Modifiers(efficiency, haste, fatigue, water, affinity, ground, foodEnergy, level);
    }

    private static Preview preview(Target target, Tool tool) {
        return HarvestRules.previewSurvival(target, tool, normal());
    }

    private static int completedDamage(Target target, Tool tool) {
        return HarvestRules.planCompletion(preview(target, tool), true, true, true, false)
            .getRequestedItemDamage();
    }

    private static void assertCompletion(CompletionStatus status, int damage, CompletionPlan plan) {
        assertEquals(status, plan.getStatus());
        assertEquals(damage, plan.getRequestedItemDamage());
        assertEquals(0.0f, plan.getHunger(), 0.0f);
    }
}
