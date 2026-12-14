package com.github.limingzxc.mitenewera.livestock;

import static org.junit.Assert.assertEquals;

import java.util.OptionalInt;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

@RunWith(Parameterized.class)
public class LivestockLoveRulesTest {

    private final LivestockBreedingRules species;

    @Parameters(name = "{0}")
    public static LivestockBreedingRules[] species() {
        return LivestockBreedingRules.values();
    }

    public LivestockLoveRulesTest(LivestockBreedingRules species) {
        this.species = species;
    }

    @Test
    public void wellAndAtFullHealthRequestsSixHundredTicks() {
        assertEquals(OptionalInt.of(600), afterEating(false, 1f, 1f, 1f, true));
    }

    @Test
    public void wellnessThresholdIsInclusive() {
        assertEquals(OptionalInt.of(600), afterEating(false, .25f, .25f, .25f, true));
    }

    @Test
    public void anySingleConditionBelowThresholdPreventsLove() {
        float below = Math.nextDown(.25f);
        assertEquals(OptionalInt.empty(), afterEating(false, below, 1f, 1f, true));
        assertEquals(OptionalInt.empty(), afterEating(false, 1f, below, 1f, true));
        assertEquals(OptionalInt.empty(), afterEating(false, 1f, 1f, below, true));
    }

    @Test
    public void wellnessCannotReplaceFullHealth() {
        assertEquals(OptionalInt.empty(), afterEating(false, 1f, 1f, 1f, false));
    }

    @Test
    public void unwellAndInjuredDoesNotRequestLove() {
        assertEquals(OptionalInt.empty(), afterEating(false, 0f, 0f, 0f, false));
    }

    @Test
    public void rottenFleshPreventsLoveEvenWhenWellAndAtFullHealth() {
        assertEquals(OptionalInt.empty(), afterEating(true, 1f, 1f, 1f, true));
    }

    private OptionalInt afterEating(boolean rottenFlesh, float food, float water, float freedom, boolean fullHealth) {
        LivestockWellness wellness = new LivestockWellness(food, water, freedom);
        return LivestockLoveRules.requestedLoveTicksAfterEating(species, rottenFlesh, wellness, fullHealth);
    }
}
