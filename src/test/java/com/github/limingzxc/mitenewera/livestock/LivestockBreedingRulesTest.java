package com.github.limingzxc.mitenewera.livestock;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

import com.github.limingzxc.mitenewera.livestock.LivestockBreedingRules.Birth;
import com.github.limingzxc.mitenewera.livestock.LivestockBreedingRules.Condition;

public class LivestockBreedingRulesTest {

    @Test
    public void cowBirthSetsAgesAndInheritsEachLowerValue() {
        assertBirthVectors(LivestockBreedingRules.COW);
    }

    @Test
    public void sheepBirthSetsAgesAndInheritsEachLowerValue() {
        assertBirthVectors(LivestockBreedingRules.SHEEP);
    }

    @Test
    public void chickenBirthSetsAgesAndInheritsEachLowerValue() {
        assertBirthVectors(LivestockBreedingRules.CHICKEN);
    }

    @Test
    public void pigBirthSetsAgesAndInheritsEachLowerValue() {
        assertBirthVectors(LivestockBreedingRules.PIG);
    }

    @Test
    public void missingParentCannotProduceABirth() {
        Condition known = new Condition(.5f, .5f, .5f);
        assertThrows(NullPointerException.class, () -> LivestockBreedingRules.COW.afterSuccessfulBreeding(null, known));
        assertThrows(NullPointerException.class, () -> LivestockBreedingRules.COW.afterSuccessfulBreeding(known, null));
    }

    @Test
    public void eachConditionValueMustBeInTheUnitInterval() {
        float[] invalid = { -Float.MIN_VALUE, Math.nextUp(1f), Float.NaN, Float.NEGATIVE_INFINITY,
            Float.POSITIVE_INFINITY };
        for (float value : invalid) {
            assertThrows(IllegalArgumentException.class, () -> new Condition(value, .5f, .5f));
            assertThrows(IllegalArgumentException.class, () -> new Condition(.5f, value, .5f));
            assertThrows(IllegalArgumentException.class, () -> new Condition(.5f, .5f, value));
        }
    }

    private static void assertBirthVectors(LivestockBreedingRules species) {
        Condition first = new Condition(.375f, .875f, .625f);
        Condition second = new Condition(.75f, .5f, 1f);
        assertBirth(species.afterSuccessfulBreeding(first, second), .375f, .5f, .625f);
        assertBirth(species.afterSuccessfulBreeding(second, first), .375f, .5f, .625f);
        assertCondition(first, .375f, .875f, .625f);
        assertCondition(second, .75f, .5f, 1f);

        Condition equalA = new Condition(1f, .625f, 0f);
        Condition equalB = new Condition(1f, .625f, 0f);
        assertBirth(species.afterSuccessfulBreeding(equalA, equalB), 1f, .625f, 0f);

        Condition lowerFreedom = new Condition(1f, .75f, .125f);
        Condition lowerFood = new Condition(0f, .75f, 1f);
        assertBirth(species.afterSuccessfulBreeding(lowerFreedom, lowerFood), 0f, .75f, .125f);
    }

    private static void assertBirth(Birth birth, float food, float water, float freedom) {
        assertEquals(16000, birth.getFirstParentAge());
        assertEquals(16000, birth.getSecondParentAge());
        assertEquals(-64000, birth.getYoungAge());
        assertCondition(birth.getYoungCondition(), food, water, freedom);
    }

    private static void assertCondition(Condition actual, float food, float water, float freedom) {
        assertEquals("food", food, actual.getFood(), 0f);
        assertEquals("water", water, actual.getWater(), 0f);
        assertEquals("freedom", freedom, actual.getFreedom(), 0f);
    }
}
