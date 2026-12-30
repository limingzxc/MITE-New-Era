package com.github.limingzxc.mitenewera.livestock;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.github.limingzxc.mitenewera.livestock.ChickenProduceRules.Outcome;
import com.github.limingzxc.mitenewera.livestock.ChickenWellnessCycleRules.Result;
import com.github.limingzxc.mitenewera.livestock.LivestockWellnessCycle.Environment;

public class ChickenWellnessCycleRulesTest {

    private static final Environment SUPPLIED = new Environment(true, true, false, false);
    private static final LivestockWellness HEALTHY = new LivestockWellness(.5f, .5f, .5f);

    @Test
    public void missedGateKeepsExistingProductionWithoutDrawingForGoods() {
        Result result = check(HEALTHY, SUPPLIED, 300, false, false, Outcome.NONE, 300, 0);
        assertSame(HEALTHY, result.getWellness());
    }

    @Test
    public void reachingTheWellnessThresholdUnlocksTheFirstFeatherRoll() {
        LivestockWellness before = new LivestockWellness(.15f, .5f, .5f);
        assertFalse(before.isWell());
        Result result = check(before, SUPPLIED, 99, false, false, Outcome.STORE_FEATHER, 0, 1, 0);
        LivestockWellness after = result.getWellness();
        assertEquals(.25f, after.getFood(), 0f);
        assertEquals(.6f, after.getWater(), 0f);
        assertEquals(.6f, after.getFreedom(), 0f);
        assertTrue(after.isWell());
        assertEquals(.15f, before.getFood(), 0f);
    }

    @Test
    public void fallingBelowTheThresholdStillChecksStoredProductionForAnEgg() {
        LivestockWellness before = new LivestockWellness(.25f, .5f, .5f);
        Environment scarce = new Environment(false, false, true, true);
        assertTrue(before.isWell());
        Result result = check(before, scarce, 200, false, false, Outcome.LAY_EGG, 0, 9, 499, 0);
        LivestockWellness after = result.getWellness();
        assertEquals(.245f, after.getFood(), .000001f);
        assertEquals(.51f, after.getWater(), .000001f);
        assertEquals(.495f, after.getFreedom(), .000001f);
        assertFalse(after.isWell());
    }

    @Test
    public void healthyChickNeverGainsButCanStillDropOneFeatherAndStop() {
        check(HEALTHY, SUPPLIED, 99, true, false, Outcome.NONE, 99, 1);
        check(HEALTHY, SUPPLIED, 350, true, true, Outcome.DROP_FEATHER, 250, 1, 0);
    }

    @Test
    public void allPositiveGateValuesUpdateOnceAndRespectThePostGainThresholds() {
        for (int gate = 1; gate < 10; gate++) {
            check(HEALTHY, SUPPLIED, 98, false, false, Outcome.NONE, 99, gate);
            check(HEALTHY, SUPPLIED, 198, false, true, Outcome.NONE, 199, gate, 499);
            check(HEALTHY, SUPPLIED, 199, false, false, Outcome.LAY_EGG, 0, gate, 1, 0);
        }
    }

    @Test
    public void featherHitStopsImmediatelyAndTwoMissesRetainTheGain() {
        check(HEALTHY, SUPPLIED, 349, false, false, Outcome.STORE_FEATHER, 250, 1, 0);
        check(HEALTHY, SUPPLIED, 349, false, true, Outcome.DROP_FEATHER, 250, 1, 0);
        check(HEALTHY, SUPPLIED, 199, false, false, Outcome.NONE, 200, 1, 499, 19);
        check(HEALTHY, SUPPLIED, 449, false, true, Outcome.LAY_EGG, 250, 1, 1, 0);
    }

    @Test
    public void suppliedWaterTakesPriorityOverRainAndValuesStayInRange() {
        LivestockWellness before = new LivestockWellness(0f, .15f, 1f);
        Environment wet = new Environment(false, true, true, false);
        Result result = check(before, wet, 0, false, false, Outcome.NONE, 0, 1);
        LivestockWellness after = result.getWellness();
        assertEquals(0f, after.getFood(), 0f);
        assertEquals(.25f, after.getWater(), 0f);
        assertEquals(1f, after.getFreedom(), 0f);
    }

    @Test
    public void invalidDrawsAndCounterErrorsStopBeforeTheNextDraw() {
        rejects(-1);
        rejects(200, -1);
        rejects(200, 10);
        rejects(200, 1, 500);
        rejects(200, 1, 1, 20);
        rejects(Integer.MAX_VALUE, 1);
        check(HEALTHY, SUPPLIED, Integer.MAX_VALUE, true, true, Outcome.DROP_FEATHER, Integer.MAX_VALUE - 100, 9, 0);
    }

    private static void rejects(int production, int... values) {
        Draws draws = new Draws(values);
        assertThrows(
            IllegalArgumentException.class,
            () -> ChickenWellnessCycleRules.step(HEALTHY, production, false, SUPPLIED, false, draws));
        draws.assertConsumed();
    }

    private static Result check(LivestockWellness before, Environment environment, int production, boolean child,
        boolean full, Outcome expected, int remaining, int... values) {
        Draws draws = new Draws(values);
        Result result = ChickenWellnessCycleRules.step(before, production, child, environment, full, draws);
        draws.assertConsumed();
        assertEquals(values[0], result.getRandomDraw());
        assertEquals(expected, result.getOutcome());
        assertEquals(remaining, result.getRemainingProduction());
        return result;
    }

    private static final class Draws implements ChickenProduceRules.RandomSource {

        private static final int[] BOUNDS = { 10, 500, 20 };
        private final int[] values;
        private int index;

        private Draws(int... values) {
            this.values = values;
        }

        @Override
        public int nextInt(int bound) {
            if (index >= values.length) throw new AssertionError("Unexpected draw with bound " + bound);
            assertEquals(BOUNDS[index], bound);
            return values[index++];
        }

        private void assertConsumed() {
            assertEquals(values.length, index);
        }
    }
}
