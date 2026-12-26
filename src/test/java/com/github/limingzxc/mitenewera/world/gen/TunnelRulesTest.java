package com.github.limingzxc.mitenewera.world.gen;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Random;

import org.junit.Test;

public class TunnelRulesTest {

    @Test
    public void sourceBiomeControlsGateAndTruncatedNodeCount() {
        checkFrequency(TunnelRules.LOWLAND, 18, 23);
        checkFrequency(TunnelRules.NORMAL, 15, 29);
        checkFrequency(TunnelRules.ICE_MOUNTAINS, 12, 34);
        checkFrequency(TunnelRules.EXTREME_HILLS, 10, 40);
    }

    private static void checkFrequency(TunnelRules rule, int gate, int nodes) {
        for (int roll = 0; roll < gate; roll++) {
            Draws random = new Draws(30, 29, 30, 29, 30, 29, gate, roll);
            assertEquals(roll == 0 ? nodes : 0, rule.nodes(random));
            random.done();
        }
    }

    @Test
    public void nestingUsesPreviousRollAndAllowsZeroEvenWithAnOpenGate() {
        Draws random = new Draws(30, 7, 8, 4, 5, 0, 10, 0);
        assertEquals(0, TunnelRules.EXTREME_HILLS.nodes(random));
        random.done();
    }

    @Test
    public void enlargedTunnelChanceIsOneHalfOnlyInsideTheCentralBand() {
        for (int y = 0; y <= 127; y++) {
            int bound = y >= 24 && y <= 32 ? 2 : 10;
            for (int roll = 0; roll < bound; roll++) {
                Draws random = new Draws(bound, roll);
                float width = TunnelRules.width(random, y, 2);
                random.done();
                if (roll != 0) assertEquals(2, width, 0);
                else if (y >= 16 && y <= 40) assertTrue(width > 3.5F);
                else assertEquals(3.5F, width, 0);
                assertEquals(roll == 0 ? 2 : 0, random.floatDraws);
            }
        }
    }

    @Test
    public void ravineGateHonorsAllHundredRollsAndOnlyTheExactExceptionalSource() {
        for (int roll = 0; roll < 100; roll++) {
            Draws random = new Draws(100, roll);
            assertEquals(roll == 0, TunnelRules.ravineStarts(random, 2, -6, 31));
            random.done();
        }
        assertTrue(TunnelRules.ravineStarts(new Draws(100, 99), 1, -6, 31));
        assertFalse(TunnelRules.ravineStarts(new Draws(100, 99), 1, -5, 31));
        assertFalse(TunnelRules.ravineStarts(new Draws(100, 99), 1, -6, 30));
    }

    private static final class Draws extends Random {

        private final int[] script;
        private int cursor;
        private int floatDraws;

        Draws(int... script) {
            this.script = script;
        }

        @Override
        public int nextInt(int bound) {
            assertEquals(script[cursor++], bound);
            return script[cursor++];
        }

        @Override
        public float nextFloat() {
            floatDraws++;
            return 0.5F;
        }

        @Override
        protected int next(int bits) {
            throw new AssertionError("Unplanned draw");
        }

        void done() {
            assertEquals(script.length, cursor);
        }
    }
}
