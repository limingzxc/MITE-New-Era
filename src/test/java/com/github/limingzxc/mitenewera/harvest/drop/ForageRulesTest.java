package com.github.limingzxc.mitenewera.harvest.drop;

import static com.github.limingzxc.mitenewera.harvest.drop.ForageRules.Drop.*;
import static org.junit.Assert.*;

import java.util.Random;

import org.junit.Test;

public final class ForageRulesTest {

    private static final class Rolls extends Random {

        private final float[] steps;
        private int next;

        private Rolls(float... steps) {
            this.steps = steps;
        }

        @Override
        public float nextFloat() {
            return steps[next++];
        }

        @Override
        public int nextInt(int bound) {
            assertEquals(2, bound);
            return (int) steps[next++];
        }

        @Override
        protected int next(int bits) {
            throw new AssertionError("Unscripted draw");
        }

        void exhausted() {
            assertEquals(steps.length, next);
        }
    }

    private static void leaves(ForageRules.Drop expected, int meta, boolean swamp, boolean jungle, float... values) {
        Rolls rolls = new Rolls(values);
        assertEquals(expected, ForageRules.leaves(meta, swamp, jungle, rolls));
        rolls.exhausted();
    }

    @Test
    public void placedAndSwampRejectBeforeTheOrdinaryLottery() {
        for (int variant = 0; variant < 4; variant++) {
            leaves(NONE, variant | 4, true, false);
            leaves(NONE, variant | 12, false, true);
        }
        leaves(NONE, 0, true, false, 0);
        leaves(SAPLING, 0, true, false, 1, .0099f);
        leaves(STICK, 8, true, false, 1, .01f, .0499f);
    }

    @Test
    public void inclusiveMissesAndSpeciesShortCircuitOnFirstSuccess() {
        leaves(SAPLING, 0, false, true, 0);
        leaves(STICK, 3, false, false, .01f, 0);
        leaves(APPLE, 0, false, false, .01f, .05f, .00499f);
        leaves(ORANGE, 8, false, true, .01f, .05f, 0);
        leaves(BANANA, 11, false, true, .01f, .05f, 0);
        leaves(NONE, 0, false, false, .01f, .05f, .005f);
        leaves(NONE, 1, false, true, .01f, .05f);
        leaves(NONE, 2, false, false, .01f, .05f);
    }

    @Test
    public void onlyPlayerHarvestOfTallGrassRollsForSeeds() {
        assertEquals(NONE, ForageRules.grass(1, false, null));
        assertEquals(NONE, ForageRules.grass(0, true, new Rolls()));
        assertEquals(NONE, ForageRules.grass(2, true, new Rolls()));
        Rolls rolls = new Rolls(.2f, .1999f);
        assertEquals(NONE, ForageRules.grass(1, true, rolls));
        assertEquals(SEEDS, ForageRules.grass(1, true, rolls));
        rolls.exhausted();
    }
}
