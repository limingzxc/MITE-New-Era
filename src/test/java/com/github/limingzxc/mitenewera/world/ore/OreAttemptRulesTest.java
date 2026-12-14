package com.github.limingzxc.mitenewera.world.ore;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.util.OptionalInt;
import java.util.Random;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.ore.OreAttemptRules.Resource;

/** WORLD-014. Each row checks the Overworld, then the Underworld without and with its offset. */
public class OreAttemptRulesTest {

    @Test
    public void dirtAndCoalHaveNoUnderworldEntries() {
        assertBudgets(Resource.DIRT, 200, null, null);
        assertBudgets(Resource.COAL, 50, null, null);
    }

    @Test
    public void gravelKeepsItsUnderworldBase() {
        assertBudgets(Resource.GRAVEL, 200, 300, 300);
    }

    @Test
    public void ordinaryOresScaleOnlyInTheOffsetUnderworld() {
        assertBudgets(Resource.COPPER, 40, 40, 320);
        assertBudgets(Resource.SILVER, 10, 10, 80);
        assertBudgets(Resource.GOLD, 20, 20, 160);
        assertBudgets(Resource.IRON, 60, 60, 480);
        assertBudgets(Resource.MITHRIL, 10, 10, 80);
        assertBudgets(Resource.REDSTONE, 10, 10, 80);
        assertBudgets(Resource.DIAMOND, 5, 5, 40);
        assertBudgets(Resource.LAPIS_LAZULI, 5, 5, 40);
    }

    @Test
    public void adamantiumHasNoOverworldEntryAndDoublesTheOffsetBudget() {
        assertBudgets(Resource.ADAMANTIUM, null, 5, 80);
    }

    @Test
    public void infestedStoneEntersTheUnderworldTableOnlyWithAnOffset() {
        assertBudgets(Resource.INFESTED_STONE, 5, null, 400);
    }

    private static void assertBudgets(Resource resource, Integer overworld, Integer unshifted, Integer shifted) {
        assertEquals(resource + " Overworld", expected(overworld), resource.overworldBudget());
        assertEquals(resource + " offset 0", expected(unshifted), resource.underworldBudget(0));
        assertEquals(resource + " offset 120", expected(shifted), resource.underworldBudget(120));
        assertEquals(resource + " offset 1", expected(shifted), resource.underworldBudget(1));
    }

    private static OptionalInt expected(Integer budget) {
        return budget == null ? OptionalInt.empty() : OptionalInt.of(budget);
    }

    @Test
    public void eachAttemptDrawsOnceAndOnlyZeroPasses() {
        for (int value = 0; value < 10; value++) {
            SingleDraw random = new SingleDraw(value);
            assertEquals("draw " + value, value == 0, OreAttemptRules.passesGate(random));
            assertEquals(1, random.calls);
        }
    }

    @Test
    public void invalidDrawsAreRejectedWithoutRetry() {
        for (int value : new int[] { -1, 10 }) {
            SingleDraw random = new SingleDraw(value);
            assertThrows(IllegalArgumentException.class, () -> OreAttemptRules.passesGate(random));
            assertEquals(1, random.calls);
        }
    }

    private static final class SingleDraw extends Random {

        private static final long serialVersionUID = 1L;
        private final int value;
        private int calls;

        private SingleDraw(int value) {
            this.value = value;
        }

        @Override
        public int nextInt(int bound) {
            assertEquals(10, bound);
            assertEquals(0, calls++);
            return value;
        }

        @Override
        protected int next(int bits) {
            throw new AssertionError("Unexpected random draw");
        }
    }
}
