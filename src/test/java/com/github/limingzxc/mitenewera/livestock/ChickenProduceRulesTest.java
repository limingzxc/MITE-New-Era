package com.github.limingzxc.mitenewera.livestock;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

import com.github.limingzxc.mitenewera.livestock.ChickenProduceRules.Decision;
import com.github.limingzxc.mitenewera.livestock.ChickenProduceRules.Outcome;
import com.github.limingzxc.mitenewera.livestock.ChickenProduceRules.RandomSource;

public class ChickenProduceRulesTest {

    @Test
    public void belowOneHundredPreservesProductionWithoutDrawing() {
        check(0, false, Outcome.NONE, 0);
        check(99, true, Outcome.NONE, 99);
    }

    @Test
    public void oneHundredUnlocksTheFeatherRollButNotTheEggRoll() {
        check(100, false, Outcome.STORE_FEATHER, 0, 0);
        check(100, true, Outcome.NONE, 100, 1);
        check(199, false, Outcome.NONE, 199, 499);
    }

    @Test
    public void featherEndsTheCheckEvenWhenEnoughProductionRemainsForAnEgg() {
        check(350, false, Outcome.STORE_FEATHER, 250, 0);
        check(350, true, Outcome.DROP_FEATHER, 250, 0);
        check(100, true, Outcome.DROP_FEATHER, 0, 0);
    }

    @Test
    public void onlyAFailedFeatherRollAtTwoHundredOrAboveAllowsOneEggRoll() {
        check(200, false, Outcome.LAY_EGG, 0, 499, 0);
        check(200, true, Outcome.NONE, 200, 499, 19);
        check(450, true, Outcome.LAY_EGG, 250, 1, 0);
        check(Integer.MAX_VALUE, false, Outcome.NONE, Integer.MAX_VALUE, 1, 1);
    }

    @Test
    public void exactlyOneLabelWinsAtEachEligibleDrawForBothInventoryStates() {
        for (boolean full : new boolean[] { false, true }) {
            check(200, full, full ? Outcome.DROP_FEATHER : Outcome.STORE_FEATHER, 100, 0);
            for (int feather = 1; feather < 500; feather++) {
                check(200, full, Outcome.LAY_EGG, 0, feather, 0);
                for (int egg = 1; egg < 20; egg++) {
                    check(200, full, Outcome.NONE, 200, feather, egg);
                }
            }
        }
    }

    @Test
    public void invalidInputsAreRejectedBeforeAnyDraw() {
        assertThrows(IllegalArgumentException.class, () -> ChickenProduceRules.evaluate(-1, false, new Draws()));
        assertThrows(IllegalArgumentException.class, () -> ChickenProduceRules.evaluate(200, false, null));
    }

    @Test
    public void invalidRollStopsTheCheckAtTheOffendingDraw() {
        for (Draws draws : new Draws[] { new Draws(-1), new Draws(500), new Draws(1, -1), new Draws(1, 20) }) {
            assertThrows(IllegalArgumentException.class, () -> ChickenProduceRules.evaluate(200, false, draws));
            draws.assertConsumed();
        }
    }

    private static void check(int production, boolean full, Outcome expected, int remaining, int... values) {
        Draws draws = new Draws(values);
        Decision result = ChickenProduceRules.evaluate(production, full, draws);
        assertEquals(expected, result.getOutcome());
        assertEquals(remaining, result.getRemainingProduction());
        draws.assertConsumed();
    }

    private static final class Draws implements RandomSource {

        private final int[] values;
        private int index;

        private Draws(int... values) {
            this.values = values;
        }

        @Override
        public int nextInt(int bound) {
            if (index >= values.length) throw new AssertionError("Unexpected draw with bound " + bound);
            assertEquals(index == 0 ? 500 : 20, bound);
            return values[index++];
        }

        private void assertConsumed() {
            assertEquals(values.length, index);
        }
    }
}
