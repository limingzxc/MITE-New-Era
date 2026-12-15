package com.github.limingzxc.mitenewera.livestock;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;

import org.junit.Test;

import com.github.limingzxc.mitenewera.livestock.CowWaterCycle.Cell;
import com.github.limingzxc.mitenewera.livestock.CowWellnessCycleRules.Outcome;
import com.github.limingzxc.mitenewera.livestock.CowWellnessCycleRules.Result;
import com.github.limingzxc.mitenewera.livestock.CowWellnessCycleRules.State;
import com.github.limingzxc.mitenewera.livestock.LivestockWaterRules.Source;

public class CowWaterCycleTest {

    private static final double EYE_Y = 65.0;
    private static final Cell WATER = new Cell(0, 0, 0, false, false, Source.WATER, 0);
    private static final Cell SNOW = new Cell(1, -1, 1, false, false, Source.SNOW, 0);
    private static final Cell BLOCKED = new Cell(0, 1, 0, true, true, Source.WATER, 0);
    private static final Cell DISTANT = new Cell(-1, 0, 2, false, false, Source.WATER, 0);

    @Test
    public void usesTheCowHeightAndEachCellsOffsets() {
        Cell upperCorner = new Cell(-1, 1, 1, false, false, Source.SNOW_BLOCK, 0);
        assertWater(.35f, upperCorner);
        assertWater(.35f, SNOW);
        assertWater(.245f, DISTANT);
        assertWater(.245f, new Cell(-2, 0, 1, false, false, Source.WATER, 0));
        assertWater(.245f, new Cell(0, -2, 0, false, false, Source.WATER, 0));

        CowWaterCycle shorter = new CowWaterCycle(
            Math.nextDown(1.0),
            EYE_Y,
            Collections.singletonList(upperCorner),
            true,
            false,
            false);
        State next = update(shorter, adult(.25f));
        assertEquals(.245f, next.getWater(), 0f);
    }

    @Test
    public void onlyBothBottomFaceFlagsTogetherBlockWater() {
        assertWater(.35f, WATER);
        assertWater(.35f, new Cell(0, 0, 0, true, false, Source.WATER, 0));
        assertWater(.35f, new Cell(0, 0, 0, false, true, Source.WATER, 0));
        assertWater(.245f, BLOCKED);
    }

    @Test
    public void aFilledCauldronMustBeStrictlyBelowThisCowsEyes() {
        Cell level = cauldron(EYE_Y);
        assertWater(.35f, cauldron(Math.nextDown(EYE_Y)));
        assertWater(.245f, level);
        assertWater(.245f, cauldron(Math.nextUp(EYE_Y)));
        assertWater(.245f, new Cell(0, 0, 0, false, false, Source.EMPTY_CAULDRON, 64));

        CowWaterCycle taller = new CowWaterCycle(
            1.75,
            Math.nextUp(EYE_Y),
            Collections.singletonList(level),
            true,
            false,
            false);
        State next = update(taller, adult(.25f));
        assertEquals(.35f, next.getWater(), 0f);
    }

    @Test
    public void oneDrinkableCellAmongRejectionsReachesTheWellnessThreshold() {
        State initial = adult(.15f);
        State next = update(cycle(false, BLOCKED, DISTANT, SNOW, cauldron(EYE_Y)), initial);

        assertFalse(
            initial.getWellness()
                .isWell());
        assertEquals(.25f, next.getWater(), 0f);
        assertTrue(
            next.getWellness()
                .isWell());
        assertEquals(48, next.getMilk());
    }

    @Test
    public void multipleSourcesInRainGiveOneWaterStepAndOneSettlement() {
        State next = update(cycle(true, WATER, SNOW, cauldron(64)), adult(.15f));

        assertEquals(.25f, next.getWater(), 0f);
        assertEquals(.6f, next.getFood(), 0f);
        assertEquals(.6f, next.getFreedom(), 0f);
        assertEquals(48, next.getMilk());
    }

    @Test
    public void emptyAndRejectedListsBothFallBackToRain() {
        for (CowWaterCycle rain : Arrays.asList(cycle(true), cycle(true, BLOCKED, DISTANT, cauldron(EYE_Y)))) {
            State next = update(rain, adult(.24f));
            assertEquals(.25f, next.getWater(), 0f);
            assertTrue(
                next.getWellness()
                    .isWell());
            assertEquals(48, next.getMilk());
        }
    }

    @Test
    public void dryCycleDropsBelowThresholdAndSettlesOnlyStoredProduction() {
        for (CowWaterCycle dry : Arrays.asList(cycle(false), cycle(false, BLOCKED, DISTANT))) {
            State initial = adult(.25f);
            State next = update(dry, initial);
            assertTrue(
                initial.getWellness()
                    .isWell());
            assertEquals(.245f, next.getWater(), 0f);
            assertFalse(
                next.getWellness()
                    .isWell());
            assertEquals(47, next.getMilk());
        }
    }

    @Test
    public void clientAndEarlyServerPhaseDoNotDrawOrSettle() {
        CowWaterCycle cycle = cycle(true, WATER, SNOW);
        State initial = adult(.15f);
        CowWellnessCycleRules.RandomSource forbidden = bound -> {
            throw new AssertionError("Unexpected cycle draw");
        };

        Result client = cycle.step(initial, false, true, forbidden);
        Result early = cycle.step(initial, true, false, forbidden);
        for (Result result : Arrays.asList(client, early)) {
            assertSame(initial, result.getState());
            assertEquals(Outcome.NOT_SERVER_CYCLE, result.getOutcome());
            assertEquals(-1, result.getRandomDraw());
        }
    }

    @Test
    public void aMissKeepsTheEntireStateIncludingResidualProduction() {
        State initial = adult(.15f);
        Result result = due(cycle(true, WATER, SNOW), initial, 0);

        assertEquals(Outcome.RANDOM_MISS, result.getOutcome());
        assertSame(initial, result.getState());
        assertEquals(40, initial.getMilk());
        assertEquals(7, initial.getProduction());
    }

    @Test
    public void availableWaterDoesNotOverrideFoodOrCrowding() {
        State initial = new State(.25f, .15f, .25f, 40, 7, false);
        CowWaterCycle noFood = new CowWaterCycle(1.75, EYE_Y, Collections.singletonList(WATER), false, false, false);
        CowWaterCycle crowded = new CowWaterCycle(1.75, EYE_Y, Collections.singletonList(WATER), true, false, true);
        State hungry = update(noFood, initial);
        State confined = update(crowded, initial);

        assertEquals(.245f, hungry.getFood(), 0f);
        assertEquals(.35f, hungry.getFreedom(), 0f);
        assertEquals(.35f, confined.getFood(), 0f);
        assertEquals(.245f, confined.getFreedom(), 0f);
        for (State next : Arrays.asList(hungry, confined)) {
            assertEquals(.25f, next.getWater(), 0f);
            assertFalse(
                next.getWellness()
                    .isWell());
            assertEquals(47, next.getMilk());
        }
    }

    @Test
    public void healthyCalfSettlesWithoutAddingProduction() {
        State calf = new State(.5f, .15f, .5f, 40, 7, true);
        State next = update(cycle(false, WATER), calf);
        assertTrue(next.isChild());
        assertTrue(
            next.getWellness()
                .isWell());
        assertEquals(47, next.getMilk());
    }

    private static Cell cauldron(double topY) {
        return new Cell(0, 0, 0, false, false, Source.CAULDRON_WITH_WATER, topY);
    }

    private static CowWaterCycle cycle(boolean raining, Cell... cells) {
        return new CowWaterCycle(1.75, EYE_Y, Arrays.asList(cells), true, raining, false);
    }

    private static State adult(float water) {
        return new State(.5f, water, .5f, 40, 7, false);
    }

    private static void assertWater(float expected, Cell cell) {
        State next = update(cycle(false, cell), adult(.25f));
        assertEquals(expected, next.getWater(), 0f);
    }

    private static State update(CowWaterCycle cycle, State initial) {
        Result result = due(cycle, initial, 1);
        assertEquals(Outcome.UPDATED, result.getOutcome());
        State next = result.getState();
        assertEquals(0, next.getProduction());
        return next;
    }

    private static Result due(CowWaterCycle cycle, State initial, int draw) {
        int[] calls = { 0 };
        Result result = cycle.step(initial, true, true, bound -> {
            assertEquals(10, bound);
            calls[0]++;
            return draw;
        });
        assertEquals(1, calls[0]);
        assertEquals(draw, result.getRandomDraw());
        return result;
    }
}
