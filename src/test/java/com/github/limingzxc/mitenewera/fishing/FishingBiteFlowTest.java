package com.github.limingzxc.mitenewera.fishing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.OptionalInt;
import java.util.Random;

import org.junit.Test;

import com.github.limingzxc.mitenewera.fishing.FishingBiteRules.Facts;
import com.github.limingzxc.mitenewera.fishing.FishingWaterRules.Cell;
import com.github.limingzxc.mitenewera.fishing.FishingWaterRules.Kind;

/** G03-15. One trace covers both environment reads and bounded draws across ADV-020 through ADV-022. */
public class FishingBiteFlowTest {

    private static final Facts PEAK = new Facts(5500, false, false, false, false, 0, false);
    private static final Cell FULL = new Cell(Kind.FULL_WATER, 0);
    private static final Cell AIR = new Cell(Kind.AIR, 0);
    private static final String HOOK = "cell 0,0,0";
    private static final String ABOVE = "cell 0,1,0";

    @Test
    public void rejectsTheHookOrCoverBeforeAnyDraw() {
        Script dry = new Script();
        dry.hook = AIR;
        assertEquals(OptionalInt.empty(), dry.check(PEAK));
        dry.assertTrace(HOOK);

        Script covered = new Script();
        covered.above = FULL;
        assertEquals(OptionalInt.empty(), covered.check(PEAK));
        covered.assertTrace(HOOK, ABOVE);
    }

    @Test
    public void rejectsUnsuitableOrUnreachableWaterBeforeTheBiteRoll() {
        Script shallow = new Script(0, 0, 6);
        shallow.target = new Cell(Kind.STILL_WATER, 7);
        assertEquals(OptionalInt.empty(), shallow.check(PEAK));
        shallow.assertTrace(HOOK, ABOVE, "draw 7", "draw 4", "draw 7", "cell -3,-3,3");

        Script blocked = new Script(6, 3, 0);
        blocked.reachable = false;
        assertEquals(OptionalInt.empty(), blocked.check(PEAK));
        blocked.assertTrace(HOOK, ABOVE, "draw 7", "draw 4", "draw 7", "cell 3,0,-3", "line 3,0,-3");
    }

    @Test
    public void firstAndLastMissNeverDrawAWindow() {
        for (int miss : new int[] { 1, 599 }) {
            Script script = new Script(0, 0, 6, miss);
            assertEquals(OptionalInt.empty(), script.check(PEAK));
            script.assertTrace(HOOK, ABOVE, "draw 7", "draw 4", "draw 7", "cell -3,-3,3", "line -3,-3,3", "draw 600");
        }
    }

    @Test
    public void aBiteOnReachableStillWaterOpensExactlyOneWindowAfterModifiers() {
        Facts modified = new Facts(6105, false, true, true, false, 3, true);
        for (int windowDraw = 0; windowDraw < 30; windowDraw++) {
            Script script = new Script(6, 3, 0, 0, windowDraw);
            script.target = new Cell(Kind.STILL_WATER, 8);
            assertEquals(OptionalInt.of(30 + windowDraw), script.check(modified));
            script.assertTrace(
                HOOK,
                ABOVE,
                "draw 7",
                "draw 4",
                "draw 7",
                "cell 3,0,-3",
                "line 3,0,-3",
                "draw 219",
                "draw 30");
        }
    }

    private static final class Script extends Random implements FishingWaterRules.Environment {

        private final List<String> trace = new ArrayList<>();
        private final int[] draws;
        private int index;
        private Cell hook = FULL;
        private Cell above = AIR;
        private Cell target = FULL;
        private boolean reachable = true;

        private Script(int... draws) {
            super(0L);
            this.draws = draws;
        }

        private OptionalInt check(Facts facts) {
            return FishingBiteFlow.check(this, facts, this);
        }

        @Override
        public Cell cellAt(int dx, int dy, int dz) {
            trace.add("cell " + dx + "," + dy + "," + dz);
            if (dx == 0 && dy == 0 && dz == 0) return hook;
            if (dx == 0 && dy == 1 && dz == 0) return above;
            return target;
        }

        @Override
        public boolean isReachableFromHook(int dx, int dy, int dz) {
            trace.add("line " + dx + "," + dy + "," + dz);
            return reachable;
        }

        @Override
        public int nextInt(int bound) {
            trace.add("draw " + bound);
            assertTrue("Unexpected draw with bound " + bound, index < draws.length);
            int draw = draws[index++];
            assertTrue("Draw " + draw + " is outside [0," + bound + ")", draw >= 0 && draw < bound);
            return draw;
        }

        @Override
        protected int next(int bits) {
            throw new AssertionError("Only bounded integer draws are expected");
        }

        private void assertTrace(String... expected) {
            assertEquals(Arrays.asList(expected), trace);
            assertEquals(draws.length, index);
        }
    }
}
