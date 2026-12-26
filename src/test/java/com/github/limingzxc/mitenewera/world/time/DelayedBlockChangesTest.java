package com.github.limingzxc.mitenewera.world.time;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class DelayedBlockChangesTest {

    private static final String WATER = "still_water";
    private static final String FLOWING_WATER = "flowing_water";
    private static final String LAVA = "still_lava";
    private static final String FLOWING_LAVA = "flowing_lava";

    private final DelayedBlockChanges<String> queue = new DelayedBlockChanges<>(
        WATER,
        FLOWING_WATER,
        LAVA,
        FLOWING_LAVA);
    private final Cell cell = new Cell();

    @Test
    public void wa05DecrementsBeforeCheckingAndWritesOnceWithFlagsThree() {
        queue.schedule(-2, 45, 7, "soil", "crop", 9, 1);
        queue.step(cell, false);
        assertEquals(1, cell.reads);
        assertEquals(1, cell.writes);
        assertEquals("crop", cell.block);
        assertEquals(9, cell.metadata);
        assertEquals(3, cell.flags);
        assertFalse(queue.isScheduledToBecome(-2, 45, 7, "crop", -1));
        queue.step(cell, true);
        assertEquals(1, cell.reads);
    }

    @Test
    public void waitsForTheLastStepAndReadsTheCurrentBlockOnlyThen() {
        queue.schedule(-2, 45, 7, "soil", "crop", 0, 2);
        queue.step(cell, false);
        assertEquals(0, cell.reads);
        cell.block = "rock";
        queue.step(cell, false);
        assertEquals(1, cell.reads);
        assertEquals(0, cell.writes);
        cell.block = "soil";
        queue.step(cell, false);
        assertEquals(1, cell.reads);
        assertEquals(0, cell.writes);
    }

    @Test
    public void flushBypassesDelayButStillRechecksEachOriginalId() {
        queue.schedule(-2, 45, 7, "soil", "crop", 2, Integer.MAX_VALUE);
        queue.schedule(-2, 45, 7, "soil", "rock", 0, 12);
        queue.step(cell, true);
        assertEquals(2, cell.reads);
        assertEquals(1, cell.writes);
        assertEquals("crop", cell.block);
        assertFalse(queue.isScheduledToBecome(-2, 45, 7, "rock", -1));
    }

    @Test
    public void onlyStillToFlowingWaterAndFlowingToStillLavaPassTheOriginalIdCheck() {
        String[] ids = { WATER, FLOWING_WATER, LAVA, FLOWING_LAVA, "soil" };
        for (String original : ids) {
            for (String current : ids) {
                Cell test = new Cell();
                test.block = current;
                queue.schedule(-2, 45, 7, original, "rock", 0, 1);
                queue.step(test, false);
                boolean permitted = current.equals(original) || WATER.equals(original) && FLOWING_WATER.equals(current)
                    || FLOWING_LAVA.equals(original) && LAVA.equals(current);
                assertEquals(original + " -> " + current, permitted ? 1 : 0, test.writes);
            }
        }
    }

    @Test
    public void queryChecksPositionAndTargetOnlyWithAnyNegativeMetadataAsWildcard() {
        queue.schedule(-2, 45, 7, "rock", "crop", 7, 1000);
        assertTrue(queue.isScheduledToBecome(-2, 45, 7, "crop", 7));
        assertTrue(queue.isScheduledToBecome(-2, 45, 7, "crop", -1));
        assertTrue(queue.isScheduledToBecome(-2, 45, 7, "crop", Integer.MIN_VALUE));
        assertFalse(queue.isScheduledToBecome(-2, 45, 7, "crop", 0));
        assertFalse(queue.isScheduledToBecome(-2, 45, 7, "rock", -1));
        assertFalse(queue.isScheduledToBecome(-1, 45, 7, "crop", -1));
        assertFalse(queue.isScheduledToBecome(-2, 44, 7, "crop", -1));
        assertFalse(queue.isScheduledToBecome(-2, 45, 8, "crop", -1));
    }

    @Test
    public void zeroAndNegativeDelaysAreDueOnTheFirstPass() {
        for (int delay : new int[] { 0, -1, Integer.MIN_VALUE }) {
            Cell test = new Cell();
            queue.schedule(-2, 45, 7, "soil", "crop", 0, delay);
            assertEquals(0, test.reads);
            queue.step(test, false);
            assertEquals(1, test.writes);
        }
    }

    @Test
    public void changesAddedByCallbacksWaitUntilTheNextPass() {
        queue.schedule(-2, 45, 7, "soil", "crop", 0, 1);
        cell.onWrite = () -> {
            assertThrows(IllegalStateException.class, () -> queue.step(cell, false));
            queue.schedule(-2, 45, 7, "crop", "soil", 0, 1);
        };
        queue.step(cell, false);
        assertEquals("crop", cell.block);
        assertTrue(queue.isScheduledToBecome(-2, 45, 7, "soil", 0));
        cell.onWrite = null;
        queue.step(cell, false);
        assertEquals("soil", cell.block);
        assertEquals(2, cell.writes);
    }

    @Test
    public void rejectsAmbiguousFluidKeysAndInvalidWritesBeforeQueuing() {
        assertThrows(IllegalArgumentException.class, () -> new DelayedBlockChanges<>(WATER, WATER, LAVA, FLOWING_LAVA));
        assertThrows(IllegalArgumentException.class, () -> queue.schedule(-2, 45, 7, "soil", "crop", -1, 1));
        assertThrows(IllegalArgumentException.class, () -> queue.schedule(-2, 45, 7, null, "crop", 0, 1));
        assertThrows(IllegalArgumentException.class, () -> queue.schedule(-2, 45, 7, "soil", null, 0, 1));
        queue.step(cell, true);
        assertEquals(0, cell.reads);
    }

    private static final class Cell implements DelayedBlockChanges.Blocks<String> {

        String block = "soil";
        int reads;
        int writes;
        int metadata;
        int flags;
        Runnable onWrite;

        @Override
        public String read(int x, int y, int z) {
            checkPosition(x, y, z);
            reads++;
            return block;
        }

        @Override
        public void write(int x, int y, int z, String target, int metadata, int flags) {
            checkPosition(x, y, z);
            writes++;
            block = target;
            this.metadata = metadata;
            this.flags = flags;
            if (onWrite != null) onWrite.run();
        }

        private static void checkPosition(int x, int y, int z) {
            assertEquals(-2, x);
            assertEquals(45, y);
            assertEquals(7, z);
        }
    }
}
