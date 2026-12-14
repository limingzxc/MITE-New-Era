package com.github.limingzxc.mitenewera.fishing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import org.junit.Test;

import com.github.limingzxc.mitenewera.fishing.FishingWaterRules.Cell;
import com.github.limingzxc.mitenewera.fishing.FishingWaterRules.Kind;

/** G03-02 / ADV-020. The trace includes every fact lookup and random draw. */
public class FishingWaterRulesTest {

    private static final Cell FULL = new Cell(Kind.FULL_WATER, 0);
    private static final Cell AIR = new Cell(Kind.AIR, 0);
    private static final Cell STILL_EIGHT = new Cell(Kind.STILL_WATER, 8);
    private static final String HOOK = "cell 0,0,0";
    private static final String ABOVE = "cell 0,1,0";

    @Test
    public void rejectsNonFullHookBeforeReadingAboveOrDrawing() {
        for (Cell hook : new Cell[] { AIR, STILL_EIGHT, new Cell(Kind.OTHER, 8) }) {
            Site site = new Site();
            site.hook = hook;
            assertFalse(site.check());
            assertEquals(Arrays.asList(HOOK), site.calls);
        }
    }

    @Test
    public void requiresAirDirectlyAboveBeforeDrawing() {
        for (Cell above : new Cell[] { FULL, STILL_EIGHT, new Cell(Kind.OTHER, 0) }) {
            Site site = new Site();
            site.above = above;
            assertFalse(site.check());
            assertEquals(Arrays.asList(HOOK, ABOVE), site.calls);
        }
    }

    @Test
    public void samplesEveryOffsetIncludingBothLimitsAndTheHookItself() {
        for (int dx = -3; dx <= 3; dx++) {
            for (int dy = -3; dy <= 0; dy++) {
                for (int dz = -3; dz <= 3; dz++) {
                    Site site = new Site();
                    assertTrue(site.check(dx + 3, dy + 3, dz + 3));
                    site.assertCheckedLine(dx + "," + dy + "," + dz);
                }
            }
        }
    }

    @Test
    public void acceptsReachableStillWaterAtMetadataEight() {
        Site site = new Site();
        site.target = STILL_EIGHT;
        assertTrue(site.check(5, 0, 2));
        site.assertCheckedLine("2,-3,-1");
    }

    @Test
    public void rejectsOtherStillWaterLevelsWithoutCheckingLine() {
        for (int metadata : new int[] { 0, 7, 9, 15 }) {
            assertRejectedHabitat(new Cell(Kind.STILL_WATER, metadata));
        }
    }

    @Test
    public void rejectsAirAndNonStillCellsEvenWithMatchingMetadata() {
        assertRejectedHabitat(AIR);
        assertRejectedHabitat(new Cell(Kind.OTHER, 8));
    }

    @Test
    public void blockedLineRejectsBothHabitatsWithoutRetry() {
        for (Cell target : new Cell[] { FULL, STILL_EIGHT }) {
            Site site = new Site();
            site.target = target;
            site.reachable = false;
            assertFalse(site.check(0, 2, 6));
            site.assertCheckedLine("-3,-1,3");
        }
    }

    private static void assertRejectedHabitat(Cell target) {
        Site site = new Site();
        site.target = target;
        assertFalse(site.check(6, 1, 0));
        assertEquals(Arrays.asList(HOOK, ABOVE, "draw 7", "draw 4", "draw 7", "cell 3,-2,-3"), site.calls);
    }

    private static final class Site implements FishingWaterRules.Environment {

        private final List<String> calls = new ArrayList<>();
        private Cell hook = FULL;
        private Cell above = AIR;
        private Cell target = FULL;
        private boolean reachable = true;

        @Override
        public Cell cellAt(int dx, int dy, int dz) {
            calls.add("cell " + dx + "," + dy + "," + dz);
            if (dx == 0 && dy == 0 && dz == 0) return hook;
            if (dx == 0 && dy == 1 && dz == 0) return above;
            return target;
        }

        @Override
        public boolean isReachableFromHook(int dx, int dy, int dz) {
            calls.add("line " + dx + "," + dy + "," + dz);
            return reachable;
        }

        private boolean check(int... draws) {
            return FishingWaterRules.isEligible(this, new Random(0L) {

                private int index;

                @Override
                public int nextInt(int bound) {
                    calls.add("draw " + bound);
                    assertTrue("Unexpected draw", index < draws.length);
                    return draws[index++];
                }

                @Override
                protected int next(int bits) {
                    throw new AssertionError("Expected only bounded integer draws");
                }
            });
        }

        private void assertCheckedLine(String offset) {
            assertEquals(
                Arrays.asList(HOOK, ABOVE, "draw 7", "draw 4", "draw 7", "cell " + offset, "line " + offset),
                calls);
        }
    }
}
