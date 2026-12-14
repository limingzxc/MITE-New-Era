package com.github.limingzxc.mitenewera.livestock;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.OptionalInt;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

@RunWith(Parameterized.class)
public class LivestockHandFeedingTest {

    private final LivestockBreedingRules species;
    private final LivestockHandFeedItem food;

    @Parameters(name = "{0}-{1}")
    public static Object[][] meals() {
        return new Object[][] { { LivestockBreedingRules.COW, LivestockHandFeedItem.WHEAT },
            { LivestockBreedingRules.SHEEP, LivestockHandFeedItem.WHEAT },
            { LivestockBreedingRules.CHICKEN, LivestockHandFeedItem.SEEDS },
            { LivestockBreedingRules.PIG, LivestockHandFeedItem.CARROT },
            { LivestockBreedingRules.PIG, LivestockHandFeedItem.BROWN_MUSHROOM } };
    }

    public LivestockHandFeedingTest(LivestockBreedingRules species, LivestockHandFeedItem food) {
        this.species = species;
        this.food = food;
    }

    @Test
    public void ineligibleItemCannotStartAMeal() {
        LivestockHandFeedItem wrongFood = species == LivestockBreedingRules.CHICKEN ? LivestockHandFeedItem.WHEAT
            : LivestockHandFeedItem.SEEDS;
        assertNoMeal(wrongFood, true);
        assertNoMeal(LivestockHandFeedItem.TALL_GRASS, true);
        assertNoMeal(LivestockHandFeedItem.OTHER, true);
    }

    @Test
    public void offeredFoodAloneDoesNotCountAsEating() {
        assertNoMeal(food, false);
    }

    @Test
    public void newlyWellAnimalRequestsSixHundredTicks() {
        LivestockWellness before = new LivestockWellness(0f, .25f, .25f);
        assertFalse(before.isWell());
        LivestockHandFeeding result = LivestockHandFeeding.evaluate(species, food, before, true, true);
        assertEquals(0f, before.getFood(), 0f);
        assertTrue(
            result.getWellness()
                .isWell());
        assertResult(result, .5f, .25f, .25f, OptionalInt.of(600));
    }

    @Test
    public void foodStopsAtOneWithoutSuppressingLove() {
        for (float initial : new float[] { .5f, .875f, 1f }) {
            LivestockWellness before = new LivestockWellness(initial, .75f, .5f);
            LivestockHandFeeding result = LivestockHandFeeding.evaluate(species, food, before, true, true);
            assertResult(result, 1f, .75f, .5f, OptionalInt.of(600));
        }
    }

    @Test
    public void lowWaterOnlyBlocksLove() {
        float below = Math.nextDown(.25f);
        LivestockWellness before = new LivestockWellness(.125f, below, 1f);
        LivestockHandFeeding result = LivestockHandFeeding.evaluate(species, food, before, true, true);
        assertResult(result, .625f, below, 1f, OptionalInt.empty());
    }

    @Test
    public void lowFreedomOnlyBlocksLove() {
        float below = Math.nextDown(.25f);
        LivestockWellness before = new LivestockWellness(.125f, 1f, below);
        LivestockHandFeeding result = LivestockHandFeeding.evaluate(species, food, before, true, true);
        assertResult(result, .625f, 1f, below, OptionalInt.empty());
    }

    @Test
    public void missingHealthOnlyBlocksLove() {
        LivestockWellness before = new LivestockWellness(.125f, .75f, .5f);
        LivestockHandFeeding result = LivestockHandFeeding.evaluate(species, food, before, true, false);
        assertTrue(
            result.getWellness()
                .isWell());
        assertResult(result, .625f, .75f, .5f, OptionalInt.empty());
    }

    private void assertNoMeal(LivestockHandFeedItem item, boolean confirmedEaten) {
        LivestockWellness before = new LivestockWellness(.25f, .75f, .5f);
        LivestockHandFeeding result = LivestockHandFeeding.evaluate(species, item, before, confirmedEaten, true);
        assertResult(result, .25f, .75f, .5f, OptionalInt.empty());
    }

    private static void assertResult(LivestockHandFeeding result, float food, float water, float freedom,
        OptionalInt loveTicks) {
        LivestockWellness after = result.getWellness();
        assertEquals(food, after.getFood(), 0f);
        assertEquals(water, after.getWater(), 0f);
        assertEquals(freedom, after.getFreedom(), 0f);
        assertEquals(loveTicks, result.getRequestedLoveTicks());
    }
}
