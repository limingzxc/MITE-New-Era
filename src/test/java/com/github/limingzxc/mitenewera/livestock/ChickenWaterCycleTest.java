package com.github.limingzxc.mitenewera.livestock;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import com.github.limingzxc.mitenewera.livestock.ChickenProduceRules.Outcome;
import com.github.limingzxc.mitenewera.livestock.ChickenProduceRules.RandomSource;
import com.github.limingzxc.mitenewera.livestock.ChickenWaterCycle.Cell;
import com.github.limingzxc.mitenewera.livestock.ChickenWellnessCycleRules.Result;
import com.github.limingzxc.mitenewera.livestock.LivestockWaterRules.Source;

public class ChickenWaterCycleTest {

    private static final double HEIGHT = .75;
    private static final double EYE_Y = 65;
    private static final Cell WATER = new Cell(0, 0, 0, false, false, Source.WATER, 0);
    private static final Cell SNOW = new Cell(1, -1, -1, false, false, Source.SNOW, 0);
    private static final Cell BLOCKED = new Cell(0, 0, 1, true, true, Source.WATER, 0);
    private static final Cell DISTANT = new Cell(0, 0, 2, false, false, Source.WATER, 0);
    private static final LivestockWellness THIRSTY = new LivestockWellness(.5f, .15f, .5f);
    private static final LivestockWellness AT_LIMIT = new LivestockWellness(.5f, .25f, .5f);

    @Test
    public void usesEachOffsetAndTheChickensFlooredHeight() {
        Cell upper = new Cell(-1, 1, 1, false, false, Source.SNOW_BLOCK, 0);
        assertSource(false, Math.nextDown(1.0), EYE_Y, upper);
        assertSource(true, 1, EYE_Y, upper);
        assertSource(true, HEIGHT, EYE_Y, SNOW);
        assertSource(false, HEIGHT, EYE_Y, new Cell(-2, 0, 0, false, false, Source.WATER, 0));
        assertSource(false, HEIGHT, EYE_Y, new Cell(0, -2, 0, false, false, Source.WATER, 0));
        assertSource(false, HEIGHT, EYE_Y, DISTANT);
    }

    @Test
    public void onlyAFlatSolidFaceAboveBlocksDrinking() {
        assertSource(true, HEIGHT, EYE_Y, WATER);
        assertSource(true, HEIGHT, EYE_Y, new Cell(0, 0, 0, true, false, Source.WATER, 0));
        assertSource(true, HEIGHT, EYE_Y, new Cell(0, 0, 0, false, true, Source.WATER, 0));
        assertSource(false, HEIGHT, EYE_Y, BLOCKED);
    }

    @Test
    public void filledCauldronTopMustBeStrictlyBelowThisChickensEyes() {
        Cell level = cauldron(EYE_Y);
        assertSource(true, HEIGHT, EYE_Y, cauldron(Math.nextDown(EYE_Y)));
        assertSource(false, HEIGHT, EYE_Y, level);
        assertSource(false, HEIGHT, EYE_Y, cauldron(Math.nextUp(EYE_Y)));
        assertSource(false, HEIGHT, EYE_Y, new Cell(0, 0, 0, false, false, Source.EMPTY_CAULDRON, 64));
        assertSource(true, HEIGHT, Math.nextUp(EYE_Y), level);
    }

    @Test
    public void oneValidCellAmongRejectionsUnlocksAFeather() {
        ChickenWaterCycle mixed = cycle(false, BLOCKED, DISTANT, SNOW, cauldron(EYE_Y));
        Result result = due(mixed, THIRSTY, 99, false, false, 1, 0);
        assertStep(result, .25f, true, Outcome.STORE_FEATHER, 0);
        assertEquals(.15f, THIRSTY.getWater(), 0f);
    }

    @Test
    public void repeatedAndDistinctSourcesInRainAdvanceOnlyOnce() {
        ChickenWaterCycle wet = cycle(true, WATER, WATER, SNOW, cauldron(64));
        assertStep(due(wet, THIRSTY, 99, false, false, 1, 0), .25f, true, Outcome.STORE_FEATHER, 0);
        assertStep(due(wet, THIRSTY, 199, false, false, 9, 499, 0), .25f, true, Outcome.LAY_EGG, 0);
    }

    @Test
    public void rainWithoutDrinkableCellsUnlocksAnEggAfterTheFeatherMiss() {
        LivestockWellness before = new LivestockWellness(.5f, .24f, .5f);
        for (ChickenWaterCycle rain : Arrays.asList(cycle(true), cycle(true, BLOCKED, DISTANT, cauldron(EYE_Y)))) {
            assertStep(due(rain, before, 199, false, false, 9, 499, 0), .25f, true, Outcome.LAY_EGG, 0);
        }
    }

    @Test
    public void dryingOutPreventsReachingEitherProductionThreshold() {
        for (ChickenWaterCycle dry : Arrays.asList(cycle(false), cycle(false, BLOCKED, DISTANT, cauldron(EYE_Y)))) {
            assertStep(due(dry, AT_LIMIT, 99, false, false, 1), .245f, false, Outcome.NONE, 99);
            assertStep(due(dry, AT_LIMIT, 199, false, false, 1, 499), .245f, false, Outcome.NONE, 199);
        }
    }

    @Test
    public void dryingOutStillChecksStoredProduction() {
        Result result = due(cycle(false), AT_LIMIT, 200, false, false, 1, 499, 0);
        assertStep(result, .245f, false, Outcome.LAY_EGG, 0);
    }

    @Test
    public void clientAndEarlyServerStepNeverDraw() {
        ChickenWaterCycle wet = cycle(true, WATER, WATER);
        RandomSource forbidden = bound -> { throw new AssertionError("Unexpected draw " + bound); };
        assertFalse(
            wet.step(false, true, THIRSTY, 200, false, false, forbidden)
                .isPresent());
        assertFalse(
            wet.step(true, false, THIRSTY, 200, false, false, forbidden)
                .isPresent());
    }

    @Test
    public void missedGateLeavesWaterAndStoredProductionUntouched() {
        Result result = due(cycle(true, WATER, SNOW), THIRSTY, 200, false, false, 0);
        assertSame(THIRSTY, result.getWellness());
        assertEquals(Outcome.NONE, result.getOutcome());
        assertEquals(200, result.getRemainingProduction());
    }

    @Test
    public void fullInventoryDropsAFeatherAndStopsWhileTwoMissesKeepTheGain() {
        ChickenWaterCycle wet = cycle(false, WATER);
        assertStep(due(wet, THIRSTY, 199, false, true, 1, 0), .25f, true, Outcome.DROP_FEATHER, 100);
        assertStep(due(wet, THIRSTY, 199, false, true, 1, 499, 19), .25f, true, Outcome.NONE, 200);
    }

    @Test
    public void suppliedFoodAndCrowdingCanEachPreventTheGain() {
        LivestockWellness before = new LivestockWellness(.25f, .15f, .25f);
        List<Cell> cells = Arrays.asList(WATER);
        ChickenWaterCycle hungry = new ChickenWaterCycle(HEIGHT, EYE_Y, cells, false, false, false);
        ChickenWaterCycle crowded = new ChickenWaterCycle(HEIGHT, EYE_Y, cells, true, false, true);
        Result noFood = due(hungry, before, 99, false, false, 1);
        Result noSpace = due(crowded, before, 99, false, false, 1);
        for (Result result : Arrays.asList(noFood, noSpace)) {
            LivestockWellness after = result.getWellness();
            assertEquals(.25f, after.getWater(), 0f);
            assertFalse(after.isWell());
            assertEquals(99, result.getRemainingProduction());
            assertEquals(Outcome.NONE, result.getOutcome());
        }
        LivestockWellness hungryAfter = noFood.getWellness();
        LivestockWellness crowdedAfter = noSpace.getWellness();
        assertEquals(.245f, hungryAfter.getFood(), 0f);
        assertEquals(.35f, hungryAfter.getFreedom(), 0f);
        assertEquals(.35f, crowdedAfter.getFood(), 0f);
        assertEquals(.245f, crowdedAfter.getFreedom(), 0f);
    }

    @Test
    public void rehydratedChickDoesNotGainProduction() {
        assertStep(due(cycle(false, WATER), THIRSTY, 99, true, false, 1), .25f, true, Outcome.NONE, 99);
    }

    private static Cell cauldron(double topY) {
        return new Cell(-1, 0, 0, false, false, Source.CAULDRON_WITH_WATER, topY);
    }

    private static ChickenWaterCycle cycle(boolean raining, Cell... cells) {
        return new ChickenWaterCycle(HEIGHT, EYE_Y, Arrays.asList(cells), true, raining, false);
    }

    private static void assertSource(boolean drinkable, double height, double eyeY, Cell cell) {
        ChickenWaterCycle cycle = new ChickenWaterCycle(height, eyeY, Arrays.asList(cell), true, false, false);
        Result result = due(cycle, AT_LIMIT, 0, false, false, 1);
        assertStep(result, drinkable ? .35f : .245f, drinkable, Outcome.NONE, drinkable ? 1 : 0);
    }

    private static void assertStep(Result result, float water, boolean well, Outcome outcome, int remaining) {
        LivestockWellness after = result.getWellness();
        assertEquals(.6f, after.getFood(), 0f);
        assertEquals(water, after.getWater(), 0f);
        assertEquals(.6f, after.getFreedom(), 0f);
        assertEquals(well, after.isWell());
        assertEquals(outcome, result.getOutcome());
        assertEquals(remaining, result.getRemainingProduction());
    }

    private static Result due(ChickenWaterCycle cycle, LivestockWellness before, int production, boolean child,
        boolean full, int... values) {
        int[] bounds = { 10, 500, 20 };
        int[] used = { 0 };
        RandomSource draws = bound -> {
            int index = used[0]++;
            assertTrue("Unexpected draw " + bound, index < values.length);
            assertEquals(bounds[index], bound);
            return values[index];
        };
        Result result = cycle.step(true, true, before, production, child, full, draws)
            .get();
        assertEquals(values.length, used[0]);
        assertEquals(values[0], result.getRandomDraw());
        return result;
    }
}
