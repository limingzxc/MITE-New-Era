package com.github.limingzxc.mitenewera.player.metabolism;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

import com.github.limingzxc.mitenewera.player.metabolism.FoodMetabolismRules.HungerStep;
import com.github.limingzxc.mitenewera.player.metabolism.FoodMetabolismRules.Rain;
import com.github.limingzxc.mitenewera.player.metabolism.FoodMetabolismRules.Water;

public class FoodMetabolismRulesTest {

    @Test
    public void pc001DistinguishesHungryStarvingAndHavingEnergy() {
        assertFalse(FoodMetabolismRules.isHungry(6));
        assertTrue(FoodMetabolismRules.isStarving(0));
        assertTrue(FoodMetabolismRules.hasFoodEnergy(6, 0));
        assertTrue(FoodMetabolismRules.isHungry(0));
        assertFalse(FoodMetabolismRules.isStarving(6));
        assertTrue(FoodMetabolismRules.hasFoodEnergy(0, 6));
        assertFalse(FoodMetabolismRules.hasFoodEnergy(0, 0));
        assertFalse(FoodMetabolismRules.isHungry(-1));
        assertFalse(FoodMetabolismRules.isStarving(-1));
        assertTrue(FoodMetabolismRules.hasFoodEnergy(Integer.MIN_VALUE, Integer.MIN_VALUE));
        assertFalse(FoodMetabolismRules.hasFoodEnergy(-1, 1));
    }

    @Test
    public void pc004ExchangesOnlyOneFoodUnitAfterAddingBaseHunger() {
        HungerStep result = step(6, 6, 8.0f, 0.0f);
        assertEquals(5, result.getSatiation());
        assertEquals(6, result.getNutrition());
        assertEquals(4.002f, result.getHunger(), 0.000001f);
        assertEquals(0.0005f, result.getNutritionOnlyHunger(), 0.0f);
    }

    @Test
    public void pc005ForcesNutritionOnlyDuringTheMainHungerExchange() {
        HungerStep result = step(6, 6, 4.0f, 4.0f);
        assertEquals(6, result.getSatiation());
        assertEquals(5, result.getNutrition());
        assertEquals(0.0f, result.getNutritionOnlyHunger(), 0.0f);
        HungerStep notReady = step(6, 6, 3.0f, 4.0f);
        assertEquals(6, notReady.getNutrition());
        assertEquals(4.0005f, notReady.getNutritionOnlyHunger(), 0.000001f);
    }

    @Test
    public void noSatiationConsumesNutritionAndNoFoodStillSettlesOneHungerExchange() {
        HungerStep nutrition = step(0, 6, 4.0f, 1.0f);
        assertEquals(0, nutrition.getSatiation());
        assertEquals(5, nutrition.getNutrition());
        assertEquals(0.0f, nutrition.getNutritionOnlyHunger(), 0.0f);
        HungerStep empty = step(0, 0, 8.0f, 1.0f);
        assertEquals(0, empty.getSatiation());
        assertEquals(0, empty.getNutrition());
        assertEquals(4.002f, empty.getHunger(), 0.000001f);
        assertEquals(1.0005f, empty.getNutritionOnlyHunger(), 0.000001f);
    }

    @Test
    public void nutritionToleranceIncludesItsNewIncrementAndNeedsPositiveNutrition() {
        HungerStep ready = step(6, 6, 4.0f, 3.9985f);
        assertEquals(5, ready.getNutrition());
        HungerStep below = step(6, 6, 4.0f, 3.998f);
        assertEquals(5, below.getSatiation());
        assertEquals(6, below.getNutrition());
        HungerStep noNutrition = step(6, 0, 4.0f, 4.0f);
        assertEquals(5, noNutrition.getSatiation());
        assertEquals(0, noNutrition.getNutrition());
        assertEquals(4.0005f, noNutrition.getNutritionOnlyHunger(), 0.000001f);
    }

    @Test
    public void hungerAdditionAppliesGlobalRateAndOnlyAnUpperLimit() {
        assertEquals(40.0f, FoodMetabolismRules.addHunger(39.9f, 1.0f, 1.0f, false), 0.0f);
        assertEquals(5.0f, FoodMetabolismRules.addHunger(1.0f, 2.0f, 2.0f, false), 0.0f);
        assertEquals(-2.0f, FoodMetabolismRules.addHunger(1.0f, -3.0f, 1.0f, false), 0.0f);
        assertEquals(45.0f, FoodMetabolismRules.addHunger(45.0f, 1.0f, 1.0f, true), 0.0f);
    }

    @Test
    public void mainHungerIsCappedBeforeOneExchangeAndNutritionOnlyRateIsIndependent() {
        HungerStep capped = FoodMetabolismRules.stepHunger(6, 6, 39.999f, 0, 1, 2, false, false, false);
        assertEquals(36.0f, capped.getHunger(), 0.0f);
        assertEquals(5, capped.getSatiation());
        assertEquals(6, capped.getNutrition());
        assertEquals(0.0005f, capped.getNutritionOnlyHunger(), 0.0f);
        HungerStep pausedMainRate = FoodMetabolismRules.stepHunger(6, 6, 3, 0, 1, 0, false, false, false);
        assertEquals(3.0f, pausedMainRate.getHunger(), 0.0f);
        assertEquals(0.0005f, pausedMainRate.getNutritionOnlyHunger(), 0.0f);
    }

    @Test
    public void newlyAddedMainHungerCanTriggerTheExchangeInTheSameStep() {
        HungerStep ready = step(6, 6, 3.999f, 0);
        assertEquals(5, ready.getSatiation());
        assertEquals(0.001f, ready.getHunger(), 0.000001f);
        HungerStep below = step(6, 6, 3.997f, 0);
        assertEquals(6, below.getSatiation());
        assertEquals(3.999f, below.getHunger(), 0.000001f);
    }

    @Test
    public void updateExemptionPreservesAllInputs() {
        HungerStep result = FoodMetabolismRules.stepHunger(6, 6, 8, 4, 1, 1, false, false, true);
        assertEquals(6, result.getSatiation());
        assertEquals(6, result.getNutrition());
        assertEquals(8.0f, result.getHunger(), 0.0f);
        assertEquals(4.0f, result.getNutritionOnlyHunger(), 0.0f);
    }

    @Test
    public void creativeSkipsBothAdditionsButDoesNotDiscardStoredExchangeProgress() {
        HungerStep result = FoodMetabolismRules.stepHunger(6, 6, 8, 0, 1, 1, true, false, false);
        assertEquals(5, result.getSatiation());
        assertEquals(4.0f, result.getHunger(), 0.0f);
        assertEquals(0.0f, result.getNutritionOnlyHunger(), 0.0f);
        HungerStep invulnerable = FoodMetabolismRules.stepHunger(6, 6, 3, 0, 1, 1, false, true, false);
        assertEquals(3.0f, invulnerable.getHunger(), 0.0f);
        assertEquals(0.0005f, invulnerable.getNutritionOnlyHunger(), 0.0f);
    }

    @Test
    public void ordinaryRainAndFeetWaterHaveAnExtraWetnessTerm() {
        assertEquals(1.375f, multiplier(Rain.ORDINARY, Water.FEET, false, false, false), 0.0f);
        assertEquals(1.25f, multiplier(Rain.ORDINARY, Water.NONE, false, false, false), 0.0f);
        assertEquals(1.25f, multiplier(Rain.NONE, Water.FEET, false, false, false), 0.0f);
        assertEquals(1.5f, multiplier(Rain.THUNDER, Water.FEET, false, false, false), 0.0f);
        assertEquals(1.5f, multiplier(Rain.ORDINARY, Water.ABOVE_FEET, false, false, false), 0.0f);
    }

    @Test
    public void freezingTakesPriorityOverHeatAndMalnourishmentIsAddedLast() {
        assertEquals(1.75f, multiplier(Rain.ORDINARY, Water.FEET, true, false, false), 0.0f);
        assertEquals(2.25f, multiplier(Rain.ORDINARY, Water.FEET, true, false, true), 0.0f);
        assertEquals(1.75f, multiplier(Rain.ORDINARY, Water.FEET, true, true, false), 0.0f);
        assertEquals(1.5f, multiplier(Rain.THUNDER, Water.ABOVE_FEET, false, true, true), 0.0f);
        assertEquals(1.0f, multiplier(Rain.THUNDER, Water.ABOVE_FEET, false, true, false), 0.0f);
        HungerStep wet = FoodMetabolismRules
            .stepHunger(6, 6, 0, 0, multiplier(Rain.ORDINARY, Water.FEET, false, false, false), 1, false, false, false);
        assertEquals(0.00275f, wet.getHunger(), 0.000000001f);
    }

    @Test
    public void coldWaterChangesExchangeTickWithoutAcceleratingNutritionOnlyHunger() {
        for (boolean freezing : new boolean[] { false, true }) {
            float rate = multiplier(Rain.NONE, Water.FEET, freezing, false, false);
            HungerStep step = FoodMetabolismRules.stepHunger(6, 6, 3.99725f, 0, rate, 1, false, false, false);
            assertEquals(freezing ? 5 : 6, step.getSatiation());
            assertEquals(6, step.getNutrition());
            assertEquals(freezing ? .00025f : 3.99975f, step.getHunger(), .000001f);
            assertEquals(.0005f, step.getNutritionOnlyHunger(), 0);
        }
    }

    @Test
    public void nonFiniteInputsAreRejected() {
        for (float invalid : new float[] { Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY }) {
            for (int field = 0; field < 4; field++) {
                float[] values = { 0, 0, 1, 1 };
                values[field] = invalid;
                try {
                    FoodMetabolismRules
                        .stepHunger(6, 6, values[0], values[1], values[2], values[3], false, false, false);
                    fail("Expected rejection of non-finite step field " + field);
                } catch (IllegalArgumentException expected) {
                    assertTrue(
                        expected.getMessage()
                            .endsWith(" must be finite"));
                }
            }
            for (int field = 0; field < 3; field++) {
                float[] values = { 0, 1, 1 };
                values[field] = invalid;
                try {
                    FoodMetabolismRules.addHunger(values[0], values[1], values[2], false);
                    fail("Expected rejection of non-finite addition field " + field);
                } catch (IllegalArgumentException expected) {
                    assertTrue(
                        expected.getMessage()
                            .endsWith(" must be finite"));
                }
            }
        }
    }

    @Test
    public void missingWeatherFactsAreRejected() {
        try {
            multiplier(null, Water.NONE, false, false, false);
            fail("Expected missing rain fact rejection");
        } catch (IllegalArgumentException expected) {
            assertEquals("Rain and water facts are required", expected.getMessage());
        }
        try {
            multiplier(Rain.NONE, null, false, false, false);
            fail("Expected missing water fact rejection");
        } catch (IllegalArgumentException expected) {
            assertEquals("Rain and water facts are required", expected.getMessage());
        }
    }

    @Test(expected = IllegalArgumentException.class)
    public void negativeFloatingOverflowIsRejectedRatherThanStored() {
        FoodMetabolismRules.addHunger(0, -Float.MAX_VALUE, Float.MAX_VALUE, false);
    }

    private static HungerStep step(int satiation, int nutrition, float hunger, float nutritionOnly) {
        return FoodMetabolismRules.stepHunger(satiation, nutrition, hunger, nutritionOnly, 1, 1, false, false, false);
    }

    private static float multiplier(Rain rain, Water water, boolean freezing, boolean hot, boolean malnourished) {
        return FoodMetabolismRules.hungerMultiplier(rain, water, freezing, hot, malnourished);
    }
}
