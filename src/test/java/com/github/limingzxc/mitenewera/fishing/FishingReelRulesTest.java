package com.github.limingzxc.mitenewera.fishing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;

import java.util.OptionalInt;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntUnaryOperator;

import org.junit.Test;

import com.github.limingzxc.mitenewera.fishing.FishingReelRules.Requests;
import com.github.limingzxc.mitenewera.fishing.FishingReelRules.Result;

/** G03-08 / ADV-022. The bite and all hook facts are supplied directly. */
public class FishingReelRulesTest {

    @Test
    public void eachSuccessfulBiteDrawsOnceForThirtyThroughFiftyNineTicks() {
        for (int draw = 0; draw < 30; draw++) {
            AtomicInteger calls = new AtomicInteger();
            assertEquals(30 + draw, FishingReelRules.windowAfterBite(scriptedDraw(draw, calls)));
            assertEquals(1, calls.get());
        }
    }

    @Test
    public void missingOrOutOfRangeDrawsAreRejectedWithoutRetrying() {
        assertThrows(IllegalArgumentException.class, () -> FishingReelRules.windowAfterBite(null));
        for (int draw : new int[] { -1, 30 }) {
            AtomicInteger calls = new AtomicInteger();
            assertThrows(
                IllegalArgumentException.class,
                () -> FishingReelRules.windowAfterBite(scriptedDraw(draw, calls)));
            assertEquals(1, calls.get());
        }
    }

    private static IntUnaryOperator scriptedDraw(int draw, AtomicInteger calls) {
        return bound -> {
            assertEquals(30, bound);
            assertEquals(0, calls.getAndIncrement());
            return draw;
        };
    }

    @Test
    public void aFishRequestsExperienceAndOnlyConsumesAnAvailableHotbarWorm() {
        for (int ticks : new int[] { 1, 30, 59 }) {
            assertFish(FishingReelRules.reelIn(ticks, false, false, false), 0, 1);
            assertFish(FishingReelRules.reelIn(ticks, false, false, true), 1, 1);
        }
    }

    @Test
    public void anEmptyReelHasNoRewardsOrBaitCostAndNoSpecifiedDamageValue() {
        for (boolean worm : new boolean[] { false, true }) {
            Result result = FishingReelRules.reelIn(0, false, false, worm);
            assertNoCatch(result);
            assertFalse(result.rodDamage.isPresent());
        }
    }

    @Test
    public void anEntityWithoutACatchableFishCostsThreeAndConsumesNoWorm() {
        Result result = FishingReelRules.reelIn(0, true, false, true);
        assertNoCatch(result);
        assertEquals(OptionalInt.of(3), result.rodDamage);
    }

    @Test
    public void groundOverridesFishDamageWithoutChangingTheRequests() {
        assertFish(FishingReelRules.reelIn(1, false, true, false), 0, 2);
        assertFish(FishingReelRules.reelIn(59, false, true, true), 1, 2);
    }

    @Test
    public void groundCostsTwoWithOrWithoutAnEntityWhenTheWindowIsClosed() {
        for (boolean entity : new boolean[] { false, true }) {
            Result result = FishingReelRules.reelIn(0, entity, true, true);
            assertNoCatch(result);
            assertEquals(OptionalInt.of(2), result.rodDamage);
        }
    }

    @Test
    public void entityDuringTheWindowLeavesOnlyTheGroundOverrideKnown() {
        for (boolean worm : new boolean[] { false, true }) {
            Result conflict = FishingReelRules.reelIn(1, true, false, worm);
            assertFalse(conflict.requests.isPresent());
            assertFalse(conflict.rodDamage.isPresent());

            Result grounded = FishingReelRules.reelIn(1, true, true, worm);
            assertFalse(grounded.requests.isPresent());
            assertEquals(OptionalInt.of(2), grounded.rodDamage);
        }
    }

    private static void assertFish(Result result, int worms, int damage) {
        Requests requests = result.requests.get();
        assertEquals(1, requests.fish);
        assertEquals(1, requests.minExperience);
        assertEquals(6, requests.maxExperience);
        assertEquals(worms, requests.rawWormsToConsume);
        assertEquals(OptionalInt.of(damage), result.rodDamage);
    }

    private static void assertNoCatch(Result result) {
        Requests requests = result.requests.get();
        assertEquals(0, requests.fish);
        assertEquals(0, requests.minExperience);
        assertEquals(0, requests.maxExperience);
        assertEquals(0, requests.rawWormsToConsume);
    }
}
