package com.github.limingzxc.mitenewera.world.spawn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.Random;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.spawn.SpawnBudgetRules.Attempts;
import com.github.limingzxc.mitenewera.world.spawn.SpawnBudgetRules.Layer;

public class SpawnBudgetRulesTest {

    @Test
    public void heightSixtyStartsTheShallowCount() {
        assertEquals(Layer.DEEP, SpawnBudgetRules.layerAt(-1));
        assertEquals(Layer.DEEP, SpawnBudgetRules.layerAt(Math.nextDown(60d)));
        assertEquals(Layer.SHALLOW, SpawnBudgetRules.layerAt(60));
        assertEquals(Layer.SHALLOW, SpawnBudgetRules.layerAt(255));
    }

    @Test
    public void wa12RejectsEachLayerAtItsOwnCapacity() {
        assertEquals(56, Layer.SHALLOW.capacity(289));
        assertEquals(112, Layer.DEEP.capacity(289));
        assertTrue(Layer.SHALLOW.hasRoom(289, 55));
        assertTrue(Layer.DEEP.hasRoom(289, 111));
        assertFalse(Layer.SHALLOW.hasRoom(289, 56));
        assertFalse(Layer.DEEP.hasRoom(289, 112));
        assertFalse(Layer.SHALLOW.hasRoom(289, 57));
        assertFalse(Layer.DEEP.hasRoom(289, 113));
    }

    @Test
    public void integerDivisionPrecedesDeepDoublingEvenAtSmallAndLargeCounts() {
        assertFalse(Layer.SHALLOW.hasRoom(0, 0));
        assertFalse(Layer.DEEP.hasRoom(5, 0));
        assertEquals(2, Layer.DEEP.capacity(6));
        assertEquals(50, Layer.SHALLOW.capacity(256));
        assertEquals(838860798, Layer.DEEP.capacity(Integer.MAX_VALUE));
    }

    @Test
    public void otherDimensionsUseTheQuarterRate() {
        float rate = SpawnBudgetRules.multiplier(false, false, false, false, false, false);
        assertEquals(.25f, rate, 0f);
        assertEquals(.025f, Layer.DEEP.chance(rate), 0f);
        assertEquals(.0425f, Layer.SHALLOW.chance(rate), 0f);
        assertEquals(rate, SpawnBudgetRules.multiplier(false, true, true, true, true, true), 0f);
    }

    @Test
    public void overworldAppliesCounterFlagsBeforeTheWeatherFloor() {
        assertEquals(1f, SpawnBudgetRules.multiplier(true, false, false, false, false, false), 0f);
        assertEquals(.5f, SpawnBudgetRules.multiplier(true, true, false, false, false, false), 0f);
        assertEquals(1f, SpawnBudgetRules.multiplier(true, true, true, false, false, false), 0f);
        assertEquals(0f, SpawnBudgetRules.multiplier(true, true, true, true, false, false), 0f);
        assertEquals(1f, SpawnBudgetRules.multiplier(true, true, false, false, true, false), 0f);
        assertEquals(1f, SpawnBudgetRules.multiplier(true, false, true, true, false, true), 0f);
        assertEquals(2f, SpawnBudgetRules.multiplier(true, false, true, false, true, true), 0f);
    }

    @Test
    public void independentDrawsUseStrictThresholdsAndNeverShortCircuit() {
        expect(1f, Math.nextDown(.1f), .17f, true, false);
        expect(1f, .1f, Math.nextDown(.17f), false, true);
        expect(2f, .19f, .33f, true, true);
        expect(.25f, .025f, .0425f, false, false);
        expect(0f, 0f, 0f, false, false);
    }

    @Test
    public void invalidFactsAreRejectedBeforeDrawing() {
        assertThrows(IllegalArgumentException.class, () -> Layer.DEEP.capacity(-1));
        assertThrows(IllegalArgumentException.class, () -> Layer.SHALLOW.hasRoom(289, -1));
        assertThrows(IllegalArgumentException.class, () -> SpawnBudgetRules.layerAt(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> SpawnBudgetRules.layerAt(Double.POSITIVE_INFINITY));
        Rolls rolls = new Rolls(0, 0);
        for (float value : new float[] { -.1f, 2.01f, Float.NaN, Float.POSITIVE_INFINITY }) {
            assertThrows(IllegalArgumentException.class, () -> SpawnBudgetRules.roll(value, rolls));
        }
        assertEquals(0, rolls.index);
    }

    private static void expect(float multiplier, float first, float second, boolean deep, boolean shallow) {
        Rolls rolls = new Rolls(first, second);
        Attempts attempts = SpawnBudgetRules.roll(multiplier, rolls);
        assertEquals(deep, attempts.deep);
        assertEquals(shallow, attempts.shallow);
        assertEquals(2, rolls.index);
    }

    private static final class Rolls extends Random {

        private final float[] draws;
        private int index;

        Rolls(float... draws) {
            this.draws = draws;
        }

        @Override
        public float nextFloat() {
            return draws[index++];
        }

        @Override
        protected int next(int bits) {
            throw new AssertionError("Expected nextFloat");
        }
    }
}
