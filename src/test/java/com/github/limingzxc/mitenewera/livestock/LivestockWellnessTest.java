package com.github.limingzxc.mitenewera.livestock;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

public class LivestockWellnessTest {

    @Test
    public void ordinaryNeedsStartStrictlyBelowHalf() {
        assertEachNeed(Math.nextDown(.5f), true, "100");
        assertEachNeed(.5f, true, "000");
        assertEachNeed(Math.nextUp(.5f), true, "000");
    }

    @Test
    public void veryHungryOrThirstyStartsStrictlyBelowOneQuarter() {
        assertEachNeed(Math.nextDown(.25f), false, "110");
        assertEachNeed(.25f, true, "100");
        assertEachNeed(Math.nextUp(.25f), true, "100");
    }

    @Test
    public void desperateNeedsStartStrictlyBelowFivePercent() {
        assertEachNeed(Math.nextDown(.05f), false, "111");
        assertEachNeed(.05f, false, "110");
        assertEachNeed(Math.nextUp(.05f), false, "110");
    }

    @Test
    public void freedomAloneCanPreventWellnessWithoutCausingEitherNeed() {
        assertState(1f, 1f, 0f, false, "000", "000");
        assertState(1f, 1f, Math.nextDown(.25f), false, "000", "000");
        assertState(1f, 1f, .25f, true, "000", "000");
        assertState(1f, 1f, Math.nextUp(.25f), true, "000", "000");
    }

    @Test
    public void anySingleMinimumBreaksATieAtTheWellnessThreshold() {
        float below = Math.nextDown(.25f);
        assertState(.25f, .25f, .25f, true, "100", "100");
        assertState(below, .25f, .25f, false, "110", "100");
        assertState(.25f, below, .25f, false, "100", "110");
        assertState(.25f, .25f, below, false, "100", "100");
    }

    @Test
    public void foodAndWaterCanReachDifferentSeveritiesOrBothEndpoints() {
        assertState(.04f, .3f, 1f, false, "111", "100");
        assertState(.3f, .04f, 1f, false, "100", "111");
        assertState(0f, 0f, 0f, false, "111", "111");
        assertState(1f, 1f, 1f, true, "000", "000");
    }

    @Test
    public void rejectsInvalidValuesInEachPosition() {
        float[] invalid = { Math.nextDown(0f), Math.nextUp(1f), Float.NaN, Float.NEGATIVE_INFINITY,
            Float.POSITIVE_INFINITY };
        for (float value : invalid) {
            assertThrows(IllegalArgumentException.class, () -> new LivestockWellness(value, 1f, 1f));
            assertThrows(IllegalArgumentException.class, () -> new LivestockWellness(1f, value, 1f));
            assertThrows(IllegalArgumentException.class, () -> new LivestockWellness(1f, 1f, value));
        }
    }

    private static void assertEachNeed(float value, boolean well, String expected) {
        assertState(value, 1f, 1f, well, expected, "000");
        assertState(1f, value, 1f, well, "000", expected);
    }

    private static void assertState(float food, float water, float freedom, boolean well, String hunger,
        String thirst) {
        LivestockWellness state = new LivestockWellness(food, water, freedom);
        String inputs = "(" + food + ", " + water + ", " + freedom + ")";
        assertEquals("well " + inputs, well, state.isWell());
        assertEquals(
            "hunger " + inputs,
            hunger,
            flags(state.isHungry(), state.isVeryHungry(), state.isDesperatelyHungry()));
        assertEquals(
            "thirst " + inputs,
            thirst,
            flags(state.isThirsty(), state.isVeryThirsty(), state.isDesperatelyThirsty()));
    }

    private static String flags(boolean ordinary, boolean very, boolean desperate) {
        return (ordinary ? "1" : "0") + (very ? "1" : "0") + (desperate ? "1" : "0");
    }
}
