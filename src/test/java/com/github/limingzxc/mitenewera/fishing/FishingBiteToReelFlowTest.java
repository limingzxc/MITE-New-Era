package com.github.limingzxc.mitenewera.fishing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Random;

import org.junit.Test;

import com.github.limingzxc.mitenewera.fishing.FishingBiteRules.Facts;
import com.github.limingzxc.mitenewera.fishing.FishingBiteToReelFlow.Result;
import com.github.limingzxc.mitenewera.fishing.FishingReelRules.Requests;
import com.github.limingzxc.mitenewera.fishing.FishingSpeciesRules.BlockKind;
import com.github.limingzxc.mitenewera.fishing.FishingSpeciesRules.Species;
import com.github.limingzxc.mitenewera.fishing.FishingWaterRules.Cell;
import com.github.limingzxc.mitenewera.fishing.FishingWaterRules.Kind;

/** G03-22. Observe one attempt and its adjacent reel in a single ordered trace. */
public class FishingBiteToReelFlowTest {

    private static final Facts NO_BAIT = new Facts(5500, false, false, false, false, 0, false);
    private static final Facts BAIT = new Facts(5500, false, false, false, false, 0, true);

    @Test
    public void rejectedWaterStillReelsWithoutReadingSpecies() {
        Script dry = new Script();
        dry.hook = Kind.OTHER;
        assertEmpty(dry.run(BAIT, false, true), OptionalInt.empty());
        dry.assertReads(0, "hook");

        Script blocked = new Script(0, 0, 6);
        blocked.reachable = false;
        assertEmpty(blocked.run(BAIT, true, true), OptionalInt.of(2));
        blocked.assertReads(0, "hook", "above", 7, 4, 7, "target", "line");
    }

    @Test
    public void missReelsWithoutWindowDrawOrSpeciesReads() {
        Script miss = new Script(0, 0, 6, 299);
        assertEmpty(miss.run(BAIT, false, true), OptionalInt.empty());
        miss.assertReads(0, "hook", "above", 7, 4, 7, "target", "line", 300);
    }

    @Test
    public void minimumWindowUsesBaitAtReelAndStopsAtDirectOrdinary() {
        Script direct = new Script(0, 0, 6, 0, 0);
        direct.ordinary = true;
        assertCatch(direct.run(NO_BAIT, false, true), 30, Species.ORDINARY, 1, 1);
        direct.assertReads(0, "hook", "above", 7, 4, 7, "target", "line", 600, 30, "ordinary");
    }

    @Test
    public void nonOceanSkipsScanAndDoesNotConsumeBaitFromTheAttempt() {
        Script inland = new Script(0, 0, 6, 0, 29);
        inland.ocean = false;
        assertCatch(inland.run(BAIT, false, false), 59, Species.ORDINARY, 0, 1);
        inland.assertReads(0, "hook", "above", 7, 4, 7, "target", "line", 300, 30, "ordinary", "ocean");
    }

    @Test
    public void shoreStopsAtFirstBlocker() {
        Script shore = new Script(0, 0, 6, 0, 0);
        shore.block = BlockKind.SAND;
        assertCatch(shore.run(NO_BAIT, true, false), 30, Species.ORDINARY, 0, 2);
        shore.assertReads(1, "hook", "above", 7, 4, 7, "target", "line", 600, 30, "ordinary", "ocean", "scan");
    }

    @Test
    public void maximumWindowInClearOceanKeepsTheCatchWhenGrounded() {
        for (boolean ground : new boolean[] { false, true }) {
            Script clear = new Script(0, 0, 6, 0, 29);
            assertCatch(clear.run(BAIT, ground, true), 59, Species.LARGE, 1, ground ? 2 : 1);
            clear.assertReads(4356, "hook", "above", 7, 4, 7, "target", "line", 300, 30, "ordinary", "ocean", "scan");
        }
    }

    private static void assertEmpty(Result result, OptionalInt damage) {
        assertEquals(OptionalInt.empty(), result.initialWindow);
        assertFalse(result.reelResult.species.isPresent());
        assertEquals(damage, result.reelResult.reel.rodDamage);
        Requests requests = result.reelResult.reel.requests.get();
        assertEquals(0, requests.fish);
        assertEquals(0, requests.minExperience);
        assertEquals(0, requests.maxExperience);
        assertEquals(0, requests.rawWormsToConsume);
    }

    private static void assertCatch(Result result, int ticks, Species species, int worms, int damage) {
        assertEquals(OptionalInt.of(ticks), result.initialWindow);
        assertEquals(Optional.of(species), result.reelResult.species);
        assertEquals(OptionalInt.of(damage), result.reelResult.reel.rodDamage);
        Requests requests = result.reelResult.reel.requests.get();
        assertEquals(1, requests.fish);
        assertEquals(1, requests.minExperience);
        assertEquals(6, requests.maxExperience);
        assertEquals(worms, requests.rawWormsToConsume);
    }

    private static final class Script extends Random implements FishingWaterRules.Environment,
        FishingSpeciesRules.Environment {

        private static final long serialVersionUID = 1L;
        private final List<Object> reads = new ArrayList<>();
        private final int[] draws;
        private int index;
        private int blocks;
        private Kind hook = Kind.FULL_WATER;
        private boolean reachable = true;
        private boolean ordinary;
        private boolean ocean = true;
        private BlockKind block = BlockKind.OTHER;

        private Script(int... draws) {
            this.draws = draws;
        }

        private Result run(Facts facts, boolean ground, boolean worm) {
            return FishingBiteToReelFlow.checkThenReel(this, facts, this, ground, worm, this::directOrdinary, this);
        }

        @Override
        public Cell cellAt(int dx, int dy, int dz) {
            if (dx == 0 && dy == 0 && dz == 0) {
                reads.add("hook");
                return new Cell(hook, 0);
            }
            if (dx == 0 && dy == 1 && dz == 0) {
                reads.add("above");
                return new Cell(Kind.AIR, 0);
            }
            assertTrue(dx == -3 && dy == -3 && dz == 3);
            reads.add("target");
            return new Cell(Kind.STILL_WATER, 8);
        }

        @Override
        public boolean isReachableFromHook(int dx, int dy, int dz) {
            assertTrue(dx == -3 && dy == -3 && dz == 3);
            reads.add("line");
            return reachable;
        }

        @Override
        public int nextInt(int bound) {
            reads.add(bound);
            assertTrue("Unexpected draw", index < draws.length);
            return draws[index++];
        }

        private boolean directOrdinary() {
            reads.add("ordinary");
            return ordinary;
        }

        @Override
        public boolean isOcean() {
            reads.add("ocean");
            return ocean;
        }

        @Override
        public BlockKind blockAt(int dx, int dy, int dz) {
            if (blocks++ == 0) reads.add("scan");
            return block;
        }

        private void assertReads(int expectedBlocks, Object... expected) {
            assertEquals(Arrays.asList(expected), reads);
            assertEquals(draws.length, index);
            assertEquals(expectedBlocks, blocks);
        }
    }
}
