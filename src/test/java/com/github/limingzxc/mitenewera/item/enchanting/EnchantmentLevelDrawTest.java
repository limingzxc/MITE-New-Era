package com.github.limingzxc.mitenewera.item.enchanting;

import static com.github.limingzxc.mitenewera.item.enchanting.EnchantmentLevelDraw.draw;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.function.IntUnaryOperator;

import org.junit.Test;

/** G02-18 / ADV-003. Check the requested bounds even when the resulting level is unchanged. */
public class EnchantmentLevelDrawTest {

    private static final IntUnaryOperator NO_DRAW = bound -> {
        throw new AssertionError("Unexpected draw with bound " + bound);
    };

    @Test
    public void thirdEntryKeepsItsLevelWithoutDrawing() {
        assertEquals(4, draw(3, 4, true, true, NO_DRAW));
    }

    @Test
    public void lastCandidateKeepsItsLevelWithoutDrawing() {
        assertEquals(4, draw(1, 4, false, true, NO_DRAW));
    }

    @Test
    public void singleLevelEnchantmentDoesNotDraw() {
        assertEquals(1, draw(2, 1, true, false, NO_DRAW));
    }

    @Test
    public void missedChanceConsumesOnlyTheFirstDraw() {
        for (int position = 1; position <= 2; position++) {
            Script script = new Script(1);
            assertEquals(4, draw(position, 4, true, true, script));
            script.assertBounds(2);
        }
    }

    @Test
    public void eitherOfTheFirstTwoEntriesCanRedrawEveryLevelIncludingTheOriginal() {
        for (int position = 1; position <= 2; position++) {
            for (int roll = 0; roll < 4; roll++) {
                Script script = new Script(0, roll);
                assertEquals(roll + 1, draw(position, 4, true, true, script));
                script.assertBounds(2, 4);
            }
        }
    }

    @Test
    public void multiLevelEnchantmentAtLevelOneStillRedrawsOnHit() {
        Script script = new Script(0, 0);
        assertEquals(1, draw(2, 1, true, true, script));
        script.assertBounds(2, 1);
    }

    @Test
    public void largestLevelCanBeRetainedWithoutOverflow() {
        Script script = new Script(0, Integer.MAX_VALUE - 1);
        assertEquals(Integer.MAX_VALUE, draw(1, Integer.MAX_VALUE, true, true, script));
        script.assertBounds(2, Integer.MAX_VALUE);
    }

    @Test
    public void invalidPositionOrLevelIsRejectedBeforeDrawing() {
        for (int invalid : new int[] { -1, 0 }) {
            assertThrows(IllegalArgumentException.class, () -> draw(invalid, 4, true, true, NO_DRAW));
            assertThrows(IllegalArgumentException.class, () -> draw(1, invalid, true, true, NO_DRAW));
        }
    }

    @Test
    public void invalidChanceStopsBeforeLevelDraw() {
        for (int invalid : new int[] { -1, 2 }) {
            Script script = new Script(invalid);
            assertThrows(IllegalArgumentException.class, () -> draw(1, 4, true, true, script));
            script.assertBounds(2);
        }
    }

    @Test
    public void invalidLevelDrawIsRejectedWithoutRetry() {
        for (int invalid : new int[] { -1, 4 }) {
            Script script = new Script(0, invalid);
            assertThrows(IllegalArgumentException.class, () -> draw(2, 4, true, true, script));
            script.assertBounds(2, 4);
        }
    }

    private static final class Script implements IntUnaryOperator {

        private final int[] values;
        private final int[] bounds;
        private int calls;

        private Script(int... values) {
            this.values = values;
            this.bounds = new int[values.length];
        }

        @Override
        public int applyAsInt(int bound) {
            assertTrue("Unexpected extra draw", calls < values.length);
            bounds[calls] = bound;
            return values[calls++];
        }

        private void assertBounds(int... expected) {
            assertEquals("Draw count", expected.length, calls);
            for (int i = 0; i < calls; i++) {
                assertEquals("Bound for draw " + i, expected[i], bounds[i]);
            }
        }
    }
}
