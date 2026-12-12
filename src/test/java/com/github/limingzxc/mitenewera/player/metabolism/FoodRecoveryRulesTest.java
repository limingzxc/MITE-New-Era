package com.github.limingzxc.mitenewera.player.metabolism;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import org.junit.Test;

import com.github.limingzxc.mitenewera.player.metabolism.FoodRecoveryRules.Context;
import com.github.limingzxc.mitenewera.player.metabolism.FoodRecoveryRules.RecoveryStep;
import com.github.limingzxc.mitenewera.player.metabolism.FoodRecoveryRules.State;

public class FoodRecoveryRulesTest {

    @Test
    public void nutritionZeroClearsHealingAccumulatesStarvationAndSubmitsOneDamage() {
        RecoveryStep result = step(
            new State(0, 2.0f, 3.0f, 0.75f, 0.999f, 2.0f, 20.0f),
            context(false, false, false, true, 0, 2));
        assertEquals(0.0f, result.getHealProgress(), 0.0f);
        assertEquals(0.001f, result.getStarveProgress(), 0.000001f);
        assertEquals(0.0f, result.getNutritionOnlyHunger(), 0.0f);
        assertEquals(1, result.getStarvationDamageRequest());
        assertEquals(0, result.getHealingRequest());
    }

    @Test
    public void starvationDamageThresholdsDependOnDifficultyAndHealth() {
        assertEquals(
            0,
            step(new State(0, 0, 4, 0, 0.999f, 1, 20), context(false, false, false, true, 0, 2))
                .getStarvationDamageRequest());
        assertEquals(
            1,
            step(new State(0, 0, 4, 0, 0.999f, 2, 20), context(false, false, false, true, 0, 2))
                .getStarvationDamageRequest());
        assertEquals(
            1,
            step(new State(0, 0, 4, 0, 0.999f, 1, 20), context(false, false, false, true, 0, 3))
                .getStarvationDamageRequest());
        assertEquals(
            0,
            step(new State(0, 0, 4, 0, 0.999f, 10, 20), context(false, false, false, true, 0, 1))
                .getStarvationDamageRequest());
        assertEquals(
            1,
            step(new State(0, 0, 4, 0, 0.999f, 11, 20), context(false, false, false, true, 0, 1))
                .getStarvationDamageRequest());
    }

    @Test
    public void nutritionRecoveryUsesNutritionBedMalnutritionAndRegenerationInOrder() {
        RecoveryStep result = step(new State(6, 0, 0, 0.9996f, 0.5f, 5, 20), context(true, false, false, true, 2, 2));
        assertEquals(1, result.getHealingRequest());
        assertEquals(0.00376f, result.getHealProgress(), 0.000001f);
        assertEquals(0.0f, result.getStarveProgress(), 0.0f);
        assertEquals(1.0f, result.getHunger(), 0.000001f);

        RecoveryStep malnourished = step(new State(6, 0, 0, 0, 0, 5, 20), context(false, false, true, true, 0, 2));
        assertEquals(0.00013f, malnourished.getHealProgress(), 0.000001f);
    }

    @Test
    public void healingIsAtMostOneAndFullOrDisabledRegenerationClearsProgress() {
        RecoveryStep one = step(new State(6, 0, 0, 2.2f, 0, 5, 20), context(false, false, false, true, 0, 2));
        assertEquals(1, one.getHealingRequest());
        assertEquals(1.20052f, one.getHealProgress(), 0.00001f);

        RecoveryStep full = step(new State(6, 0, 0, 0.99f, 0, 20, 20), context(false, false, false, true, 0, 2));
        assertEquals(0.0f, full.getHealProgress(), 0.0f);
        RecoveryStep disabled = step(new State(6, 0, 0, 0.99f, 0, 5, 20), context(false, false, false, false, 0, 2));
        assertEquals(0.0f, disabled.getHealProgress(), 0.0f);
    }

    @Test
    public void hitListBedHungerIsChargedAfterTheExchangePhaseAndCanBeExempt() {
        RecoveryStep charged = step(new State(6, 3.96f, 0, 0, 0, 5, 20), context(true, true, false, false, 0, 2));
        assertEquals(4.0f, charged.getHunger(), 0.0f);
        assertEquals(0, charged.getHealingRequest());
        RecoveryStep exempt = step(new State(6, 3.96f, 0, 0, 0, 5, 20), context(true, true, false, false, 0, 2, true));
        assertEquals(3.96f, exempt.getHunger(), 0.0f);
    }

    @Test
    public void nonZeroNutritionClearsOldStarvationProgress() {
        RecoveryStep result = step(new State(1, 0, 0, 0, 0.8f, 5, 20), context(false, false, false, true, 0, 2));
        assertEquals(0.0f, result.getStarveProgress(), 0.0f);
        assertEquals(0.00042f, result.getHealProgress(), 0.000001f);
    }

    @Test
    public void peacefulHealingIsAnIndependentTwentyTickEntry() {
        assertEquals(1, FoodRecoveryRules.peacefulHealingRequest(0, 20, true, 5, 20));
        assertEquals(1, FoodRecoveryRules.peacefulHealingRequest(0, 40, true, 5, 20));
        assertEquals(0, FoodRecoveryRules.peacefulHealingRequest(0, 12, true, 5, 20));
        assertEquals(0, FoodRecoveryRules.peacefulHealingRequest(0, 24, true, 5, 20));
        assertEquals(0, FoodRecoveryRules.peacefulHealingRequest(1, 20, true, 5, 20));
        assertEquals(0, FoodRecoveryRules.peacefulHealingRequest(0, 20, false, 5, 20));
        assertEquals(0, FoodRecoveryRules.peacefulHealingRequest(0, 20, true, 20, 20));
    }

    @Test
    public void wholeUpdateExemptionPreservesInputs() {
        RecoveryStep result = step(
            new State(0, 8, 4, 0.75f, 0.8f, 2, 20),
            context(true, true, false, true, 3, 3, false, true));
        assertEquals(8.0f, result.getHunger(), 0.0f);
        assertEquals(4.0f, result.getNutritionOnlyHunger(), 0.0f);
        assertEquals(0.75f, result.getHealProgress(), 0.0f);
        assertEquals(0.8f, result.getStarveProgress(), 0.0f);
        assertEquals(0, result.getHealingRequest());
        assertEquals(0, result.getStarvationDamageRequest());
    }

    @Test
    public void nonFiniteAndInvalidInputsAreRejected() {
        try {
            new State(1, Float.NaN, 0, 0, 0, 1, 20);
            fail("Expected non-finite state rejection");
        } catch (IllegalArgumentException expected) {
            assertEquals("Hunger must be finite", expected.getMessage());
        }
        try {
            context(false, false, false, true, -1, 0);
            fail("Expected negative regeneration level rejection");
        } catch (IllegalArgumentException expected) {
            assertEquals("Regeneration enchantment level must be nonnegative", expected.getMessage());
        }
        try {
            new Context(false, false, false, true, 0, 0, Float.POSITIVE_INFINITY, false, false);
            fail("Expected non-finite rate rejection");
        } catch (IllegalArgumentException expected) {
            assertEquals("Global hunger rate must be finite", expected.getMessage());
        }
    }

    @Test
    public void recoveryRateRetainsFloat32OperationOrder() {
        Context normal = context(false, false, false, true, 0, 2);
        assertEquals(0x3a08509c, Float.floatToIntBits(step(new State(6, 0, 0, 0, 0, 5, 20), normal).getHealProgress()));
        RecoveryStep bed = step(new State(6, 0, 0, 0, 0, 5, 20), context(true, false, false, true, 0, 2));
        assertEquals(0.00208f, bed.getHealProgress(), 0.0f);
        RecoveryStep malnourishedBed = step(new State(6, 0, 0, 0, 0, 5, 20), context(true, false, true, true, 0, 2));
        assertEquals(0.00052f, malnourishedBed.getHealProgress(), 0.0f);
    }

    @Test
    public void crossingStarvationThresholdSettlesOnceEvenWhenDamageIsNotSubmitted() {
        RecoveryStep below = step(new State(0, 0, 4, 0.8f, 0.997f, 1, 20), context(false, false, false, true, 0, 2));
        assertEquals(0.999f, below.getStarveProgress(), 0.0000001f);
        assertEquals(4.0f, below.getNutritionOnlyHunger(), 0.0f);
        RecoveryStep cappedByHealth = step(
            new State(0, 0, 4, 0.8f, 2.5f, 1, 20),
            context(false, false, false, true, 0, 2));
        assertEquals(1.502f, cappedByHealth.getStarveProgress(), 0.000001f);
        assertEquals(0.0f, cappedByHealth.getNutritionOnlyHunger(), 0.0f);
        assertEquals(0, cappedByHealth.getStarvationDamageRequest());
    }

    @Test
    public void floatAccumulationTriggersStarvationOnUpdate501AndHealingOnUpdate1924() {
        float starveProgress = 0;
        Context starving = context(false, false, false, true, 0, 3);
        for (int update = 1; update <= 501; update++) {
            RecoveryStep result = step(new State(0, 0, 0, 0, starveProgress, 5, 20), starving);
            assertEquals("starvation update " + update, update == 501 ? 1 : 0, result.getStarvationDamageRequest());
            starveProgress = result.getStarveProgress();
        }
        float healProgress = 0;
        Context recovering = context(false, false, false, true, 0, 3);
        for (int update = 1; update <= 1924; update++) {
            RecoveryStep result = step(new State(6, 0, 0, healProgress, 0, 5, 20), recovering);
            assertEquals("healing update " + update, update == 1924 ? 1 : 0, result.getHealingRequest());
            healProgress = result.getHealProgress();
        }
    }

    @Test
    public void hungerExchangeCanReachZeroNutritionBeforeRecoveryInTheSameUpdate() {
        FoodMetabolismRules.HungerStep exchange = FoodMetabolismRules.stepHunger(0, 1, 4, 3, 1, 1, false, false, false);
        RecoveryStep result = step(
            new State(
                exchange.getNutrition(),
                exchange.getHunger(),
                exchange.getNutritionOnlyHunger(),
                0.99f,
                0.999f,
                2,
                20),
            context(false, false, false, true, 0, 2));
        assertEquals(0, result.getHealingRequest());
        assertEquals(0.0f, result.getHealProgress(), 0.0f);
        assertEquals(1, result.getStarvationDamageRequest());
    }

    @Test
    public void bedChargeAndHealingUseSharedHungerRateAndUpperCapWithoutAnotherFoodExchange() {
        RecoveryStep result = step(
            new State(6, 39.5f, 2, 0.999f, 0, 5, 20),
            new Context(true, true, false, true, 0, 2, 2, false, false));
        assertEquals(1, result.getHealingRequest());
        assertEquals(40.0f, result.getHunger(), 0.0f);
        assertEquals(2.0f, result.getNutritionOnlyHunger(), 0.0f);
        RecoveryStep exempt = step(
            new State(6, 45, 2, 0.999f, 0, 5, 20),
            new Context(true, true, false, true, 0, 2, 2, true, false));
        assertEquals(1, exempt.getHealingRequest());
        assertEquals(45.0f, exempt.getHunger(), 0.0f);
    }

    @Test
    public void bedHitListRequiresBothFactsAndHealingMayRunWithoutSleep() {
        RecoveryStep notInBed = step(new State(6, 0, 0, 0, 0, 5, 20), context(false, true, false, true, 0, 2));
        RecoveryStep notOnList = step(new State(6, 0, 0, 0, 0, 5, 20), context(true, false, false, true, 0, 2));
        assertEquals(0.0f, notInBed.getHunger(), 0.0f);
        assertEquals(0.0f, notOnList.getHunger(), 0.0f);
        assertEquals(0.00208f, notOnList.getHealProgress(), 0.0f);
    }

    @Test
    public void deadHealthPreservesProgressBeforeEitherRecoveryBranch() {
        for (int nutrition : new int[] { 0, 6 }) {
            RecoveryStep result = step(
                new State(nutrition, 8, 4, 0.8f, 0.999f, 0, 20),
                context(true, true, false, true, 0, 3));
            assertEquals(8.0f, result.getHunger(), 0.0f);
            assertEquals(4.0f, result.getNutritionOnlyHunger(), 0.0f);
            assertEquals(0.8f, result.getHealProgress(), 0.0f);
            assertEquals(0.999f, result.getStarveProgress(), 0.0f);
            assertEquals(0, result.getHealingRequest());
            assertEquals(0, result.getStarvationDamageRequest());
        }
    }

    @Test
    public void everyStateFloatAndPeacefulHealthMustBeFinite() {
        for (float invalid : new float[] { Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY }) {
            for (int field = 0; field < 6; field++) {
                float[] values = { 0, 0, 0, 0, 5, 20 };
                values[field] = invalid;
                try {
                    new State(6, values[0], values[1], values[2], values[3], values[4], values[5]);
                    fail("Expected non-finite state field " + field + " rejection");
                } catch (IllegalArgumentException expected) {
                    assertEquals(
                        true,
                        expected.getMessage()
                            .endsWith(" must be finite"));
                }
            }
            try {
                FoodRecoveryRules.peacefulHealingRequest(0, 20, true, invalid, 20);
                fail("Expected non-finite health rejection");
            } catch (IllegalArgumentException expected) {
                assertEquals("Health must be finite", expected.getMessage());
            }
        }
    }

    @Test(expected = IllegalArgumentException.class)
    public void missingStateIsRejected() {
        step(null, context(false, false, false, true, 0, 2));
    }

    @Test(expected = IllegalArgumentException.class)
    public void missingContextIsRejected() {
        step(new State(6, 0, 0, 0, 0, 5, 20), null);
    }

    private static RecoveryStep step(State state, Context context) {
        return FoodRecoveryRules.step(state, context);
    }

    private static Context context(boolean inBed, boolean onHitList, boolean malnourished, boolean natural,
        int regenerationLevel, int difficulty) {
        return context(inBed, onHitList, malnourished, natural, regenerationLevel, difficulty, false, false);
    }

    private static Context context(boolean inBed, boolean onHitList, boolean malnourished, boolean natural,
        int regenerationLevel, int difficulty, boolean hungerExempt) {
        return context(inBed, onHitList, malnourished, natural, regenerationLevel, difficulty, hungerExempt, false);
    }

    private static Context context(boolean inBed, boolean onHitList, boolean malnourished, boolean natural,
        int regenerationLevel, int difficulty, boolean hungerExempt, boolean updateExempt) {
        return new Context(
            inBed,
            onHitList,
            malnourished,
            natural,
            regenerationLevel,
            difficulty,
            1,
            hungerExempt,
            updateExempt);
    }
}
