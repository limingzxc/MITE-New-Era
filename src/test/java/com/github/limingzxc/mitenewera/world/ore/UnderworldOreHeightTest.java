package com.github.limingzxc.mitenewera.world.ore;

import static com.github.limingzxc.mitenewera.world.ore.UnderworldOreHeight.Kind.ADAMANTIUM;
import static com.github.limingzxc.mitenewera.world.ore.UnderworldOreHeight.Kind.NON_ORE;
import static com.github.limingzxc.mitenewera.world.ore.UnderworldOreHeight.Kind.OTHER_ORE;
import static com.github.limingzxc.mitenewera.world.ore.UnderworldOreHeight.sampleY;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.function.IntUnaryOperator;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.ore.UnderworldOreHeight.Kind;

/** G04-07 / WORLD-016. Check every possible height draw, including the overlap of the two ranges. */
public class UnderworldOreHeightTest {

    @Test
    public void zeroOffsetSkipsTheBranchDrawForEveryKind() {
        for (Kind kind : Kind.values()) {
            assertSingleDraw(kind, 0, 256);
        }
    }

    @Test
    public void adamantiumDrawsOnlyFromTheLowRangeWithoutAddingTheOffset() {
        assertSingleDraw(ADAMANTIUM, 120, 136);
    }

    @Test
    public void lowRangeWidthTracksTheNonzeroOffset() {
        assertSingleDraw(ADAMANTIUM, 1, 17);
        assertSingleDraw(ADAMANTIUM, 240, 256);
    }

    @Test
    public void otherOreUsesThreeLowBucketsAndOneFullHeightBucket() {
        int[] bounds = { 136, 136, 136, 256 };
        for (int bucket = 0; bucket < bounds.length; bucket++) {
            for (int y = 0; y < bounds[bucket]; y++) {
                Script script = new Script(4, bucket, bounds[bucket], y);
                assertEquals(y, sampleY(OTHER_ORE, 120, script));
                script.assertExhausted();
            }
        }
    }

    @Test
    public void nonOreSuchAsGravelOrSilverfishBlocksAlwaysDrawsFullHeight() {
        assertSingleDraw(NON_ORE, 120, 256);
    }

    @Test
    public void rejectsMissingInputsAndImpossibleLowRangesBeforeDrawing() {
        Script empty = new Script();
        assertThrows(NullPointerException.class, () -> sampleY(null, 120, empty));
        assertThrows(NullPointerException.class, () -> sampleY(ADAMANTIUM, 120, null));
        for (int offset : new int[] { -16, 241, Integer.MIN_VALUE, Integer.MAX_VALUE }) {
            assertThrows(IllegalArgumentException.class, () -> sampleY(OTHER_ORE, offset, empty));
        }
    }

    @Test
    public void rejectsOutOfRangeBranchAndHeightDrawsWithoutRetrying() {
        assertRejected(OTHER_ORE, new Script(4, -1));
        assertRejected(OTHER_ORE, new Script(4, 4));
        assertRejected(OTHER_ORE, new Script(4, 0, 136, 136));
        assertRejected(ADAMANTIUM, new Script(136, -1));
        assertRejected(NON_ORE, new Script(256, 256));
    }

    private static void assertSingleDraw(Kind kind, int offset, int bound) {
        for (int y = 0; y < bound; y++) {
            Script script = new Script(bound, y);
            assertEquals(y, sampleY(kind, offset, script));
            script.assertExhausted();
        }
    }

    private static void assertRejected(Kind kind, Script script) {
        assertThrows(IllegalArgumentException.class, () -> sampleY(kind, 120, script));
        script.assertExhausted();
    }

    private static final class Script implements IntUnaryOperator {

        private final int[] pairs;
        private int index;

        private Script(int... boundAndValuePairs) {
            pairs = boundAndValuePairs;
        }

        @Override
        public int applyAsInt(int bound) {
            assertTrue("Unexpected draw", index < pairs.length);
            assertEquals(pairs[index++], bound);
            return pairs[index++];
        }

        private void assertExhausted() {
            assertEquals("Unused draws", pairs.length, index);
        }
    }
}
