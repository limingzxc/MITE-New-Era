package com.github.limingzxc.mitenewera.livestock;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import com.github.limingzxc.mitenewera.livestock.CowWellnessCycleRules.Environment;
import com.github.limingzxc.mitenewera.livestock.CowWellnessCycleRules.Outcome;
import com.github.limingzxc.mitenewera.livestock.CowWellnessCycleRules.Result;
import com.github.limingzxc.mitenewera.livestock.CowWellnessCycleRules.State;

public class CowWellnessCycleRulesTest {

    @Test
    public void nonServerOrNonDuePhaseDoesNotDrawOrChangeState() {
        State initial = new State(.4f, .4f, .4f, 60, 3, false);
        Environment environment = new Environment(true, true, false, false);
        RecordingRandom random = new RecordingRandom(1);

        Result client = CowWellnessCycleRules.step(initial, environment, false, true, random);
        assertEquals(Outcome.NOT_SERVER_CYCLE, client.getOutcome());
        assertSame(initial, client.getState());
        assertEquals(-1, client.getRandomDraw());

        Result early = CowWellnessCycleRules.step(initial, environment, true, false, random);
        assertEquals(Outcome.NOT_SERVER_CYCLE, early.getOutcome());
        assertSame(initial, early.getState());
        assertTrue(random.bounds.isEmpty());
    }

    @Test
    public void randomMissLeavesEnvironmentAndResidualProductionUntouched() {
        State initial = new State(.2f, .4f, .4f, 50, 7, false);
        Environment environment = new Environment(true, true, false, false);
        RecordingRandom random = new RecordingRandom(0);

        Result result = CowWellnessCycleRules.step(initial, environment, true, true, random);

        assertEquals(Outcome.RANDOM_MISS, result.getOutcome());
        assertSame(initial, result.getState());
        assertEquals(0, result.getRandomDraw());
        assertEquals(1, random.bounds.size());
        assertEquals(Integer.valueOf(10), random.bounds.get(0));
        assertEquals(
            .2f,
            result.getState()
                .getFood(),
            0f);
        assertEquals(
            50,
            result.getState()
                .getMilk());
        assertEquals(
            7,
            result.getState()
                .getProduction());
    }

    @Test
    public void updateCanCrossWellnessThresholdUpAndSettleProductionOnce() {
        State initial = new State(.2f, .3f, .3f, 40, 9, false);
        Result result = CowWellnessCycleRules
            .step(initial, new Environment(true, true, false, false), true, true, new RecordingRandom(1));

        State next = result.getState();
        assertEquals(Outcome.UPDATED, result.getOutcome());
        assertTrue(
            !initial.getWellness()
                .isWell());
        assertTrue(
            next.getWellness()
                .isWell());
        assertEquals(.3f, next.getFood(), 0.000001f);
        assertEquals(50, next.getMilk());
        assertEquals(0, next.getProduction());

        Result afterMiss = CowWellnessCycleRules
            .step(next, new Environment(true, true, false, false), true, true, new RecordingRandom(0));
        assertSame(next, afterMiss.getState());
        assertEquals(
            50,
            afterMiss.getState()
                .getMilk());
        assertEquals(
            0,
            afterMiss.getState()
                .getProduction());
    }

    @Test
    public void updateCanCrossWellnessThresholdDownAndStillSettleResidual() {
        State initial = new State(Math.nextUp(.25f), 1f, 1f, 90, 8, false);
        Result result = CowWellnessCycleRules
            .step(initial, new Environment(false, true, false, true), true, true, new RecordingRandom(1));

        State next = result.getState();
        assertTrue(
            initial.getWellness()
                .isWell());
        assertTrue(
            !next.getWellness()
                .isWell());
        assertEquals(0, next.getProduction());
        assertEquals(98, next.getMilk());
        assertEquals(Math.nextUp(.25f) - .005f, next.getFood(), 0.000001f);
    }

    @Test
    public void childNeverAddsProductionButTheCycleStillSettlesExistingProduction() {
        State initial = new State(.5f, .5f, .5f, 20, 6, true);
        Result result = CowWellnessCycleRules
            .step(initial, new Environment(true, true, false, false), true, true, new RecordingRandom(1));

        State next = result.getState();
        assertTrue(
            next.getWellness()
                .isWell());
        assertEquals(26, next.getMilk());
        assertEquals(0, next.getProduction());
        assertTrue(next.isChild());

        Result second = CowWellnessCycleRules
            .step(next, new Environment(true, true, false, false), true, true, new RecordingRandom(1));
        assertEquals(
            26,
            second.getState()
                .getMilk());
        assertEquals(
            0,
            second.getState()
                .getProduction());
    }

    @Test
    public void foodWaterRainAndCrowdingUseTheirIndependentAdjustments() {
        State initial = new State(.5f, .5f, .5f, 100, 0, false);
        Result result = CowWellnessCycleRules
            .step(initial, new Environment(false, false, true, true), true, true, new RecordingRandom(9));

        State next = result.getState();
        assertEquals(.495f, next.getFood(), 0.000001f);
        assertEquals(.51f, next.getWater(), 0.000001f);
        assertEquals(.495f, next.getFreedom(), 0.000001f);
        assertEquals(0, next.getProduction());
        assertEquals(100, next.getMilk());
    }

    @Test
    public void valuesClampAtTheUnitIntervalBeforeWellnessIsReevaluated() {
        State initial = new State(0f, 0f, 1f, 0, 0, true);
        Result result = CowWellnessCycleRules
            .step(initial, new Environment(false, false, false, false), true, true, new RecordingRandom(1));

        assertEquals(
            0f,
            result.getState()
                .getFood(),
            0f);
        assertEquals(
            0f,
            result.getState()
                .getWater(),
            0f);
        assertEquals(
            1f,
            result.getState()
                .getFreedom(),
            0f);
    }

    @Test
    public void invalidInputsAreRejectedWithoutAnImplicitCyclePhase() {
        assertThrows(IllegalArgumentException.class, () -> new State(.5f, .5f, .5f, 0, -1, false));
        assertThrows(
            IllegalArgumentException.class,
            () -> CowWellnessCycleRules.step(
                new State(.5f, .5f, .5f, 0, 0, false),
                new Environment(false, false, false, false),
                true,
                true,
                new RecordingRandom(10)));
        assertThrows(
            NullPointerException.class,
            () -> CowWellnessCycleRules.step(
                new State(.5f, .5f, .5f, 0, 0, false),
                new Environment(false, false, false, false),
                true,
                true,
                null));

        Result inactive = CowWellnessCycleRules.step(
            new State(.5f, .5f, .5f, 0, 0, false),
            new Environment(false, false, false, false),
            false,
            true,
            null);
        assertEquals(Outcome.NOT_SERVER_CYCLE, inactive.getOutcome());
    }

    @Test
    public void adultHealthyProductionOverflowIsRejectedBeforeSettlement() {
        assertThrows(
            IllegalArgumentException.class,
            () -> CowWellnessCycleRules.step(
                new State(.5f, .5f, .5f, 40, Integer.MAX_VALUE, false),
                new Environment(true, true, false, false),
                true,
                true,
                new RecordingRandom(1)));
    }

    private static final class RecordingRandom implements CowWellnessCycleRules.RandomSource {

        private final int value;
        private final List<Integer> bounds = new ArrayList<Integer>();

        private RecordingRandom(int value) {
            this.value = value;
        }

        @Override
        public int nextInt(int bound) {
            bounds.add(bound);
            return value;
        }
    }
}
