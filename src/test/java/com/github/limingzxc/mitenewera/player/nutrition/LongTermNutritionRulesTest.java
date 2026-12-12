package com.github.limingzxc.mitenewera.player.nutrition;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.github.limingzxc.mitenewera.player.nutrition.LongTermNutritionRules.EffectKind;
import com.github.limingzxc.mitenewera.player.nutrition.LongTermNutritionRules.EffectRequest;
import com.github.limingzxc.mitenewera.player.nutrition.LongTermNutritionRules.Intake;
import com.github.limingzxc.mitenewera.player.nutrition.LongTermNutritionRules.IntakeResult;
import com.github.limingzxc.mitenewera.player.nutrition.LongTermNutritionRules.ResistanceTier;
import com.github.limingzxc.mitenewera.player.nutrition.LongTermNutritionRules.State;
import com.github.limingzxc.mitenewera.player.nutrition.LongTermNutritionRules.Update;

public class LongTermNutritionRulesTest {

    @Test
    public void malnourishmentUsesProteinOrPhytonutrientsAndNeverEssentialFat() {
        assertTrue(state(0, 0, 5, 0, ResistanceTier.NONE).isMalnourished());
        assertTrue(state(5, 0, 0, 0, ResistanceTier.NONE).isMalnourished());
        assertTrue(state(0, 0, 0, 0, ResistanceTier.NONE).isMalnourished());
        assertEquals(false, state(5, 0, 5, 0, ResistanceTier.NONE).isMalnourished());
    }

    @Test
    public void nonCreativeUpdateDecrementsEachPositiveStoreAndResistanceExactlyOnce() {
        Update update = LongTermNutritionRules.advanceUpdate(state(2, 1, 9, 96000, ResistanceTier.MEDIUM), false);
        assertEquals(
            1,
            update.getState()
                .getProtein());
        assertEquals(
            0,
            update.getState()
                .getEssentialFat());
        assertEquals(
            8,
            update.getState()
                .getPhytonutrients());
        assertEquals(
            95999,
            update.getState()
                .getInsulinResistance());
        assertEquals(
            ResistanceTier.MEDIUM,
            update.getState()
                .getResistanceTier());
        assertEquals(false, update.isMalnourished());
    }

    @Test
    public void updateClampsAllDepletionAtZeroAndClearsResistanceTierAtZero() {
        Update update = LongTermNutritionRules.advanceUpdate(state(0, 1, 0, 1, ResistanceTier.LIGHT), false);
        assertEquals(
            0,
            update.getState()
                .getProtein());
        assertEquals(
            0,
            update.getState()
                .getEssentialFat());
        assertEquals(
            0,
            update.getState()
                .getPhytonutrients());
        assertEquals(
            0,
            update.getState()
                .getInsulinResistance());
        assertEquals(
            ResistanceTier.NONE,
            update.getState()
                .getResistanceTier());
        assertEquals(true, update.isMalnourished());
    }

    @Test
    public void creativeUpdatePreservesTheWholeImmutableState() {
        State before = state(2, 3, 0, 1, ResistanceTier.LIGHT);
        Update update = LongTermNutritionRules.advanceUpdate(before, true);
        assertSame(before, update.getState());
        assertEquals(true, update.isMalnourished());
    }

    @Test
    public void taggedFoodAddsNominalNutritionTimesEightThousandToEachMatchingStock() {
        IntakeResult result = LongTermNutritionRules
            .applyIntake(state(100, 200, 300, 0, ResistanceTier.NONE), new Intake(2, 0, true, false, true, false));
        assertEquals(
            16100,
            result.getState()
                .getProtein());
        assertEquals(
            200,
            result.getState()
                .getEssentialFat());
        assertEquals(
            16300,
            result.getState()
                .getPhytonutrients());
        assertEquals(16000L, result.getRequestedProteinGain());
        assertEquals(0L, result.getRequestedFatGain());
        assertEquals(16000L, result.getRequestedPhytonutrientGain());
    }

    @Test
    public void seedsAddTwoThousandEssentialFatWithoutInventingOtherTags() {
        IntakeResult result = LongTermNutritionRules
            .applyIntake(state(0, 15, 0, 0, ResistanceTier.NONE), new Intake(0, 0, false, false, false, true));
        assertEquals(
            0,
            result.getState()
                .getProtein());
        assertEquals(
            2015,
            result.getState()
                .getEssentialFat());
        assertEquals(
            0,
            result.getState()
                .getPhytonutrients());
        assertEquals(2000L, result.getRequestedFatGain());
    }

    @Test
    public void nutrientOverflowDoesNotReduceTheRequestedFeedAmountAndClampsTheStore() {
        IntakeResult result = LongTermNutritionRules
            .applyIntake(state(159999, 0, 0, 0, ResistanceTier.NONE), new Intake(2, 0, true, false, false, false));
        assertEquals(16000L, result.getRequestedProteinGain());
        assertEquals(
            160000,
            result.getState()
                .getProtein());
    }

    @Test
    public void largeValidNominalNutritionUsesWideArithmeticBeforeStockCapacityClamp() {
        IntakeResult result = LongTermNutritionRules.applyIntake(
            state(0, 0, 0, 0, ResistanceTier.NONE),
            new Intake(Integer.MAX_VALUE, 0, true, true, true, true));
        long gain = (long) Integer.MAX_VALUE * 8000L;
        assertEquals(gain, result.getRequestedProteinGain());
        assertEquals(gain + 2000L, result.getRequestedFatGain());
        assertEquals(gain, result.getRequestedPhytonutrientGain());
        assertEquals(
            160000,
            result.getState()
                .getProtein());
        assertEquals(
            160000,
            result.getState()
                .getEssentialFat());
        assertEquals(
            160000,
            result.getState()
                .getPhytonutrients());
    }

    @Test
    public void float32SugarConversionTruncatesTowardZeroAtTheLightThreshold() {
        IntakeResult below = LongTermNutritionRules
            .applyIntake(state(0, 0, 0, 0, ResistanceTier.NONE), new Intake(0, 9999.0f, false, false, false, false));
        assertEquals(47995, below.getResistanceIncrement());
        assertEquals(
            47995,
            below.getState()
                .getInsulinResistance());
        assertEquals(
            ResistanceTier.NONE,
            below.getState()
                .getResistanceTier());
        assertTrue(
            below.getEffects()
                .isEmpty());

        IntakeResult at = LongTermNutritionRules
            .applyIntake(state(0, 0, 0, 0, ResistanceTier.NONE), new Intake(0, 10000.0f, false, false, false, false));
        assertEquals(48000, at.getResistanceIncrement());
        assertEquals(
            ResistanceTier.LIGHT,
            at.getState()
                .getResistanceTier());
        assertEquals(
            1,
            at.getEffects()
                .size());
        assertEffect(
            at.getEffects()
                .get(0),
            EffectKind.CONFUSION,
            1,
            400);
    }

    @Test
    public void aSmallPositiveGainOnAnExistingTierRequestsConfusionButNotPoison() {
        IntakeResult result = LongTermNutritionRules
            .applyIntake(state(0, 0, 0, 96000, ResistanceTier.MEDIUM), new Intake(0, 0.5f, false, false, false, false));
        assertEquals(2, result.getResistanceIncrement());
        assertEquals(
            96002,
            result.getState()
                .getInsulinResistance());
        assertEquals(
            ResistanceTier.MEDIUM,
            result.getState()
                .getResistanceTier());
        assertEquals(
            1,
            result.getEffects()
                .size());
        assertEffect(
            result.getEffects()
                .get(0),
            EffectKind.CONFUSION,
            2,
            400);
    }

    @Test
    public void anIncreaseCrossingTheHeavyThresholdRequestsConfusionThenPoison() {
        IntakeResult result = LongTermNutritionRules
            .applyIntake(state(0, 0, 0, 0, ResistanceTier.NONE), new Intake(0, 30000.0f, false, false, false, false));
        assertEquals(144000, result.getResistanceIncrement());
        assertEquals(
            ResistanceTier.HEAVY,
            result.getState()
                .getResistanceTier());
        assertEquals(
            2,
            result.getEffects()
                .size());
        assertEffect(
            result.getEffects()
                .get(0),
            EffectKind.CONFUSION,
            3,
            400);
        assertEffect(
            result.getEffects()
                .get(1),
            EffectKind.POISON,
            0,
            3000);
    }

    @Test
    public void heavyPoisonRequestUsesTheHundredTickMinimumAndTheCurrentPositiveGain() {
        IntakeResult atCap = LongTermNutritionRules
            .applyIntake(state(0, 0, 0, 192000, ResistanceTier.HEAVY), new Intake(0, 0.5f, false, false, false, false));
        assertEquals(
            192000,
            atCap.getState()
                .getInsulinResistance());
        assertEquals(
            2,
            atCap.getEffects()
                .size());
        assertEffect(
            atCap.getEffects()
                .get(1),
            EffectKind.POISON,
            0,
            100);

        IntakeResult aboveMinimum = LongTermNutritionRules.applyIntake(
            state(0, 0, 0, 100000, ResistanceTier.HEAVY),
            new Intake(0, 1500.0f, false, false, false, false));
        assertEquals(
            150,
            aboveMinimum.getEffects()
                .get(1)
                .getDuration());
    }

    @Test
    public void resistanceAdditionSaturatesAtTheDocumentedCapWithoutIntegerWraparound() {
        IntakeResult result = LongTermNutritionRules.applyIntake(
            state(0, 0, 0, 191999, ResistanceTier.HEAVY),
            new Intake(0, Float.POSITIVE_INFINITY, false, false, false, false));
        assertEquals(Integer.MAX_VALUE, result.getResistanceIncrement());
        assertEquals(
            192000,
            result.getState()
                .getInsulinResistance());
        assertEquals(
            ResistanceTier.HEAVY,
            result.getState()
                .getResistanceTier());
        assertEquals(
            Integer.MAX_VALUE / 48,
            result.getEffects()
                .get(1)
                .getDuration());
    }

    @Test
    public void resistanceSubtractionSaturatesAtZeroAndCannotRequestAddedEffects() {
        IntakeResult result = LongTermNutritionRules.applyIntake(
            state(0, 0, 0, 10, ResistanceTier.LIGHT),
            new Intake(0, Float.NEGATIVE_INFINITY, false, false, false, false));
        assertEquals(Integer.MIN_VALUE, result.getResistanceIncrement());
        assertEquals(
            0,
            result.getState()
                .getInsulinResistance());
        assertEquals(
            ResistanceTier.NONE,
            result.getState()
                .getResistanceTier());
        assertTrue(
            result.getEffects()
                .isEmpty());
    }

    @Test
    public void nanSugarUsesTheSourceJavaFloatToIntConversionAndAddsNothing() {
        IntakeResult result = LongTermNutritionRules.applyIntake(
            state(0, 0, 0, 48000, ResistanceTier.LIGHT),
            new Intake(0, Float.NaN, false, false, false, false));
        assertEquals(0, result.getResistanceIncrement());
        assertEquals(
            48000,
            result.getState()
                .getInsulinResistance());
        assertEquals(
            ResistanceTier.LIGHT,
            result.getState()
                .getResistanceTier());
        assertTrue(
            result.getEffects()
                .isEmpty());
    }

    @Test
    public void hysteresisRetainsTheHigherTierUntilTheLowerThresholdIsPassed() {
        State heavy = state(1, 1, 1, 144000, ResistanceTier.HEAVY);
        Update oneTick = LongTermNutritionRules.advanceUpdate(heavy, false);
        assertEquals(
            143999,
            oneTick.getState()
                .getInsulinResistance());
        assertEquals(
            ResistanceTier.HEAVY,
            oneTick.getState()
                .getResistanceTier());

        State medium = state(1, 1, 1, 96000, ResistanceTier.MEDIUM);
        Update belowMedium = LongTermNutritionRules.advanceUpdate(medium, false);
        assertEquals(
            95999,
            belowMedium.getState()
                .getInsulinResistance());
        assertEquals(
            ResistanceTier.MEDIUM,
            belowMedium.getState()
                .getResistanceTier());
    }

    @Test
    public void storedResistanceDecaysThroughHysteresisToEachLowerTier() {
        State value = state(1, 1, 1, 144000, ResistanceTier.HEAVY);
        for (int tick = 0; tick < 48001; tick++) {
            value = LongTermNutritionRules.advanceUpdate(value, false)
                .getState();
        }
        assertEquals(95999, value.getInsulinResistance());
        assertEquals(ResistanceTier.MEDIUM, value.getResistanceTier());

        for (int tick = 0; tick < 48000; tick++) {
            value = LongTermNutritionRules.advanceUpdate(value, false)
                .getState();
        }
        assertEquals(47999, value.getInsulinResistance());
        assertEquals(ResistanceTier.LIGHT, value.getResistanceTier());
    }

    @Test
    public void resistanceAtOneFullyClearsOnTheNextNonCreativeUpdate() {
        Update update = LongTermNutritionRules.advanceUpdate(state(1, 1, 1, 1, ResistanceTier.LIGHT), false);
        assertEquals(
            0,
            update.getState()
                .getInsulinResistance());
        assertEquals(
            ResistanceTier.NONE,
            update.getState()
                .getResistanceTier());
    }

    @Test
    public void foodNutrientAndResistanceResultsDoNotMutateTheirInputState() {
        State before = state(10, 20, 30, 95999, ResistanceTier.MEDIUM);
        IntakeResult result = LongTermNutritionRules.applyIntake(before, new Intake(1, 0.5f, true, true, false, false));
        assertEquals(10, before.getProtein());
        assertEquals(20, before.getEssentialFat());
        assertEquals(30, before.getPhytonutrients());
        assertEquals(95999, before.getInsulinResistance());
        assertEquals(
            8010,
            result.getState()
                .getProtein());
        assertEquals(
            8020,
            result.getState()
                .getEssentialFat());
        assertEquals(
            30,
            result.getState()
                .getPhytonutrients());
    }

    @Test
    public void effectRequestListIsImmutable() {
        IntakeResult result = LongTermNutritionRules
            .applyIntake(state(0, 0, 0, 0, ResistanceTier.NONE), new Intake(0, 10000, false, false, false, false));
        assertThrows(
            UnsupportedOperationException.class,
            () -> result.getEffects()
                .add(
                    result.getEffects()
                        .get(0)));
    }

    @Test(expected = IllegalArgumentException.class)
    public void negativeNominalNutritionIsRejectedAtTheContentBoundary() {
        new Intake(-1, 0, true, false, false, false);
    }

    @Test(expected = IllegalArgumentException.class)
    public void outOfDomainStocksAreRejectedInsteadOfSilentlyNormalized() {
        state(160001, 0, 0, 0, ResistanceTier.NONE);
    }

    @Test(expected = IllegalArgumentException.class)
    public void missingResistanceTierIsRejected() {
        new State(0, 0, 0, 0, null);
    }

    @Test(expected = IllegalArgumentException.class)
    public void aResistanceTierThatCouldNotHaveBeenReachedFromItsStoredValueIsRejected() {
        state(0, 0, 0, 0, ResistanceTier.HEAVY);
    }

    @Test(expected = IllegalArgumentException.class)
    public void missingStateIsRejectedAtUpdateBoundary() {
        LongTermNutritionRules.advanceUpdate(null, false);
    }

    private static State state(int protein, int fat, int phytonutrients, int resistance, ResistanceTier tier) {
        return new State(protein, fat, phytonutrients, resistance, tier);
    }

    private static void assertEffect(EffectRequest effect, EffectKind kind, int amplifier, int duration) {
        assertEquals(kind, effect.getKind());
        assertEquals(amplifier, effect.getAmplifier());
        assertEquals(duration, effect.getDuration());
    }
}
