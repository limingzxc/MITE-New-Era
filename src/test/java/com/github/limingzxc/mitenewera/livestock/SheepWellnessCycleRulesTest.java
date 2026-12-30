package com.github.limingzxc.mitenewera.livestock;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.OptionalInt;

import org.junit.Test;

import com.github.limingzxc.mitenewera.livestock.LivestockWellnessCycle.Environment;
import com.github.limingzxc.mitenewera.livestock.SheepWellnessCycleRules.Result;

public class SheepWellnessCycleRulesTest {

    private static final Environment SUPPLIED = new Environment(true, true, false, false);
    private static final LivestockWellness HEALTHY = new LivestockWellness(.5f, .5f, .5f);

    @Test
    public void zeroSkipsUpdateAndProduction() {
        Result result = check(HEALTHY, 7, false, SUPPLIED, 0);
        assertSame(HEALTHY, result.getWellness());
        assertEquals(OptionalInt.empty(), result.getCheckedProduction());
        assertEquals(7, result.getRemainingProduction());
    }

    @Test
    public void everyPositiveDrawUpdatesAndClearsOnce() {
        for (int draw = 1; draw <= 9; draw++) {
            Result result = check(HEALTHY, 7, false, SUPPLIED, draw);
            assertUpdated(result, .6f, .6f, .6f, 8);
        }
    }

    @Test
    public void adultReachingThresholdGainsBeforeClearing() {
        LivestockWellness before = new LivestockWellness(.15f, .5f, .5f);
        assertFalse(before.isWell());
        Result result = check(before, 0, false, SUPPLIED, 1);
        assertUpdated(result, .25f, .6f, .6f, 1);
        assertTrue(
            result.getWellness()
                .isWell());
        assertEquals(.15f, before.getFood(), 0f);
    }

    @Test
    public void newlyUnwellAdultStillClearsStoredProduction() {
        LivestockWellness before = new LivestockWellness(.5f, .5f, .25f);
        assertTrue(before.isWell());
        Environment crowdedInRain = new Environment(true, false, true, true);
        Result result = check(before, 7, false, crowdedInRain, 9);
        assertUpdated(result, .6f, .51f, .245f, 7);
        assertFalse(
            result.getWellness()
                .isWell());
    }

    @Test
    public void healthyLambClearsWithoutGainOrGrazing() {
        LivestockWellness before = new LivestockWellness(.2f, .5f, .5f);
        Result result = check(before, 7, true, SUPPLIED, 2);
        // Available food gives only the wellness step, never the lamb's grazing bonus.
        assertUpdated(result, .3f, .6f, .6f, 7);
        assertTrue(
            result.getWellness()
                .isWell());
    }

    @Test
    public void thirstyAdultClearsWithoutGain() {
        LivestockWellness before = new LivestockWellness(.5f, .1f, .5f);
        Environment dry = new Environment(true, false, false, false);
        Result result = check(before, 7, false, dry, 3);
        assertUpdated(result, .6f, .095f, .6f, 7);
        assertFalse(
            result.getWellness()
                .isWell());
    }

    @Test
    public void zeroProductionIsStillChecked() {
        Result result = check(HEALTHY, 0, true, SUPPLIED, 4);
        assertUpdated(result, .6f, .6f, .6f, 0);
    }

    @Test
    public void sharedCycleValidatesDrawAndCounter() {
        assertThrows(IllegalArgumentException.class, () -> check(HEALTHY, 7, false, SUPPLIED, -1));
        assertThrows(IllegalArgumentException.class, () -> check(HEALTHY, 7, false, SUPPLIED, 10));
        assertThrows(IllegalArgumentException.class, () -> check(HEALTHY, -1, false, SUPPLIED, 0));
        assertThrows(IllegalArgumentException.class, () -> check(HEALTHY, Integer.MAX_VALUE, false, SUPPLIED, 1));
        Result result = check(HEALTHY, Integer.MAX_VALUE, true, SUPPLIED, 1);
        assertUpdated(result, .6f, .6f, .6f, Integer.MAX_VALUE);
    }

    private static Result check(LivestockWellness before, int production, boolean child, Environment environment,
        int draw) {
        int[] calls = { 0 };
        Result result = SheepWellnessCycleRules.step(before, production, child, environment, bound -> {
            assertEquals(10, bound);
            assertEquals(0, calls[0]++);
            return draw;
        });
        assertEquals(1, calls[0]);
        assertEquals(draw, result.getRandomDraw());
        return result;
    }

    private static void assertUpdated(Result result, float food, float water, float freedom, int checked) {
        LivestockWellness after = result.getWellness();
        assertEquals(food, after.getFood(), .000001f);
        assertEquals(water, after.getWater(), .000001f);
        assertEquals(freedom, after.getFreedom(), .000001f);
        assertEquals(OptionalInt.of(checked), result.getCheckedProduction());
        assertEquals(0, result.getRemainingProduction());
    }
}
