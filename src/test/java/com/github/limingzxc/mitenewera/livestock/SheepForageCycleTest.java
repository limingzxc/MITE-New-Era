package com.github.limingzxc.mitenewera.livestock;

import static com.github.limingzxc.mitenewera.livestock.LivestockForageBlock.GRASS;
import static com.github.limingzxc.mitenewera.livestock.LivestockForageBlock.OTHER;
import static com.github.limingzxc.mitenewera.livestock.LivestockForageBlock.PLANT_YELLOW;
import static com.github.limingzxc.mitenewera.livestock.LivestockForageBlock.TALL_GRASS;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.OptionalInt;

import org.junit.Test;

import com.github.limingzxc.mitenewera.livestock.SheepForageCycle.Cell;
import com.github.limingzxc.mitenewera.livestock.SheepWellnessCycleRules.Result;

public class SheepForageCycleTest {

    private static final double HEIGHT = 1.75;
    private static final LivestockWellness BEFORE = new LivestockWellness(.25f, .5f, .5f);
    private static final Cell GRASS_HERE = new Cell(0, 0, 0, GRASS);
    private static final Cell FLOWER = new Cell(1, 0, 0, PLANT_YELLOW);
    private static final Cell DISTANT = new Cell(0, 0, 2, TALL_GRASS);

    @Test
    public void emptyAndRejectedCellsLeaveNoFood() {
        assertNoFood(cycle(HEIGHT));
        assertNoFood(cycle(HEIGHT, FLOWER, DISTANT));

        LivestockWellness fed = new LivestockWellness(.5f, .5f, .5f);
        assertUpdated(step(cycle(HEIGHT), fed, 0, false, 1), .495f, .6f, .6f, true, 1);
    }

    @Test
    public void usesTheSheepDietEvenWhereCowsDiffer() {
        assertFood(cycle(HEIGHT, GRASS_HERE));
        assertFood(cycle(HEIGHT, new Cell(0, 0, 0, TALL_GRASS)));
        assertNoFood(cycle(HEIGHT, new Cell(0, 0, 0, PLANT_YELLOW)));
        assertNoFood(cycle(HEIGHT, new Cell(0, 0, 0, OTHER)));
        assertFalse(GRASS.isFoodFor(LivestockBreedingRules.COW, HEIGHT, 0, 0, 0));
        assertTrue(PLANT_YELLOW.isFoodFor(LivestockBreedingRules.COW, HEIGHT, 0, 0, 0));
    }

    @Test
    public void checksOffsetsOnAllThreeAxes() {
        assertFood(cycle(HEIGHT, new Cell(-1, -1, 1, GRASS)));
        assertFood(cycle(HEIGHT, new Cell(1, 1, -1, TALL_GRASS)));
        for (int outside : new int[] { -2, 2 }) {
            assertNoFood(cycle(HEIGHT, new Cell(outside, 0, 0, GRASS)));
            assertNoFood(cycle(HEIGHT, new Cell(0, outside, 0, GRASS)));
            assertNoFood(cycle(HEIGHT, new Cell(0, 0, outside, GRASS)));
        }
    }

    @Test
    public void usesTheSheepHeightForTheUpperLayer() {
        Cell upper = new Cell(0, 1, 0, TALL_GRASS);
        assertNoFood(cycle(Math.nextDown(1.0), upper));
        assertFood(cycle(1.0, upper));
    }

    @Test
    public void oneValidCellAmongRejectionsReachesTheThreshold() {
        SheepForageCycle mixed = cycle(HEIGHT, FLOWER, DISTANT, GRASS_HERE, new Cell(0, -1, 0, OTHER));
        LivestockWellness hungry = new LivestockWellness(.15f, .5f, .5f);
        Result result = step(mixed, hungry, 7, false, 1);
        assertUpdated(result, .25f, .6f, .6f, true, 8);
    }

    @Test
    public void manySourcesGiveOneStepForEachPositiveDraw() {
        SheepForageCycle many = cycle(HEIGHT, GRASS_HERE, new Cell(1, 0, 1, TALL_GRASS), new Cell(-1, -1, 0, GRASS));
        for (int draw = 1; draw <= 9; draw++) {
            assertUpdated(step(many, BEFORE, 7, false, draw), .35f, .6f, .6f, true, 8);
        }
    }

    @Test
    public void aMissPreservesWellnessAndProduction() {
        for (SheepForageCycle observed : Arrays.asList(cycle(HEIGHT), cycle(HEIGHT, GRASS_HERE, FLOWER))) {
            Result result = step(observed, BEFORE, 7, false, 0);
            assertSame(BEFORE, result.getWellness());
            assertEquals(OptionalInt.empty(), result.getCheckedProduction());
            assertEquals(7, result.getRemainingProduction());
        }
    }

    @Test
    public void forwardsWaterRainAndCrowdingIndependently() {
        LivestockWellness before = new LivestockWellness(.25f, .25f, .25f);
        SheepForageCycle dry = new SheepForageCycle(HEIGHT, Collections.singletonList(GRASS_HERE), false, false, false);
        SheepForageCycle rain = new SheepForageCycle(HEIGHT, Collections.singletonList(GRASS_HERE), false, true, false);
        SheepForageCycle crowd = new SheepForageCycle(HEIGHT, Collections.singletonList(GRASS_HERE), false, true, true);
        assertUpdated(step(dry, before, 7, false, 1), .35f, .245f, .35f, false, 7);
        assertUpdated(step(rain, before, 7, false, 1), .35f, .26f, .35f, true, 8);
        assertUpdated(step(crowd, before, 7, false, 1), .35f, .26f, .245f, false, 7);
    }

    @Test
    public void aHealthyLambClearsOnlyStoredProduction() {
        SheepForageCycle observed = cycle(HEIGHT, GRASS_HERE);
        assertUpdated(step(observed, BEFORE, 7, true, 1), .35f, .6f, .6f, true, 7);
        assertUpdated(step(observed, BEFORE, 0, true, 1), .35f, .6f, .6f, true, 0);
    }

    private static SheepForageCycle cycle(double height, Cell... cells) {
        return new SheepForageCycle(height, Arrays.asList(cells), true, false, false);
    }

    private static Result step(SheepForageCycle observed, LivestockWellness before, int production, boolean child,
        int draw) {
        int[] calls = { 0 };
        Result result = observed.step(before, production, child, bound -> {
            assertEquals(10, bound);
            assertEquals(0, calls[0]++);
            return draw;
        });
        assertEquals(1, calls[0]);
        assertEquals(draw, result.getRandomDraw());
        return result;
    }

    private static void assertFood(SheepForageCycle observed) {
        assertUpdated(step(observed, BEFORE, 7, false, 1), .35f, .6f, .6f, true, 8);
    }

    private static void assertNoFood(SheepForageCycle observed) {
        assertUpdated(step(observed, BEFORE, 7, false, 1), .245f, .6f, .6f, false, 7);
    }

    private static void assertUpdated(Result result, float food, float water, float freedom, boolean well,
        int checked) {
        LivestockWellness after = result.getWellness();
        assertEquals(food, after.getFood(), .000001f);
        assertEquals(water, after.getWater(), .000001f);
        assertEquals(freedom, after.getFreedom(), .000001f);
        assertEquals(well, after.isWell());
        assertEquals(OptionalInt.of(checked), result.getCheckedProduction());
        assertEquals(0, result.getRemainingProduction());
    }
}
