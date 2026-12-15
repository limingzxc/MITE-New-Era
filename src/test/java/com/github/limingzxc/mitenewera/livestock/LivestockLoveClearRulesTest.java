package com.github.limingzxc.mitenewera.livestock;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

@RunWith(Parameterized.class)
public class LivestockLoveClearRulesTest {

    private final LivestockBreedingRules species;

    @Parameters(name = "{0}")
    public static LivestockBreedingRules[] species() {
        return LivestockBreedingRules.values();
    }

    public LivestockLoveClearRulesTest(LivestockBreedingRules species) {
        this.species = species;
    }

    @Test
    public void negativeAgeRequestsClear() {
        assertTrue(LivestockLoveClearRules.shouldClearForAge(species, -42));
    }

    @Test
    public void positiveAgeRequestsClear() {
        assertTrue(LivestockLoveClearRules.shouldClearForAge(species, 42));
    }

    @Test
    public void minusOneAtCheckRequestsClear() {
        assertTrue(LivestockLoveClearRules.shouldClearForAge(species, -1));
    }

    @Test
    public void zeroDoesNotRequestClear() {
        assertFalse(LivestockLoveClearRules.shouldClearForAge(species, 0));
    }

    @Test
    public void plusOneAtCheckRequestsClear() {
        assertTrue(LivestockLoveClearRules.shouldClearForAge(species, 1));
    }

    @Test
    public void minimumAgeRequestsClear() {
        assertTrue(LivestockLoveClearRules.shouldClearForAge(species, Integer.MIN_VALUE));
    }

    @Test
    public void maximumAgeRequestsClear() {
        assertTrue(LivestockLoveClearRules.shouldClearForAge(species, Integer.MAX_VALUE));
    }
}
