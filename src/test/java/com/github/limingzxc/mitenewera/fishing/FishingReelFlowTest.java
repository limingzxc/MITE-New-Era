package com.github.limingzxc.mitenewera.fishing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Optional;
import java.util.OptionalInt;

import org.junit.Test;

import com.github.limingzxc.mitenewera.fishing.FishingReelFlow.Result;
import com.github.limingzxc.mitenewera.fishing.FishingReelRules.Requests;
import com.github.limingzxc.mitenewera.fishing.FishingSpeciesRules.BlockKind;
import com.github.limingzxc.mitenewera.fishing.FishingSpeciesRules.Species;

/** G03-18 / ADV-022. Count reads across the reel and species rules in a single call. */
public class FishingReelFlowTest {

    @Test
    public void closedWindowsKeepZeroRequestsAndSkipSpecies() {
        for (int ticks : new int[] { -1, 0 }) {
            assertEmptyReel(ticks, false, false, OptionalInt.empty());
            assertEmptyReel(ticks, true, false, OptionalInt.of(3));
            assertEmptyReel(ticks, false, true, OptionalInt.of(2));
            assertEmptyReel(ticks, true, true, OptionalInt.of(2));
        }
    }

    private static void assertEmptyReel(int ticks, boolean entity, boolean ground, OptionalInt damage) {
        Script script = new Script(false, true, BlockKind.OTHER);
        Result result = FishingReelFlow.reelIn(ticks, entity, ground, true, script::directOrdinary, script);
        Requests requests = result.reel.requests.get();
        assertEquals(0, requests.fish);
        assertEquals(0, requests.minExperience);
        assertEquals(0, requests.maxExperience);
        assertEquals(0, requests.rawWormsToConsume);
        assertEquals(damage, result.reel.rodDamage);
        assertFalse(result.species.isPresent());
        script.assertReads(0, 0, 0);
    }

    @Test
    public void entityInOpenWindowLeavesRequestsAndSpeciesUnresolvedEvenOnGround() {
        for (boolean worm : new boolean[] { false, true }) {
            Script script = new Script(true, false, BlockKind.OTHER);
            Result conflict = FishingReelFlow.reelIn(1, true, false, worm, script::directOrdinary, script);
            assertFalse(conflict.reel.requests.isPresent());
            assertFalse(conflict.reel.rodDamage.isPresent());
            assertFalse(conflict.species.isPresent());
            script.assertReads(0, 0, 0);

            Result grounded = FishingReelFlow.reelIn(1, true, true, worm, script::directOrdinary, script);
            assertFalse(grounded.reel.requests.isPresent());
            assertEquals(OptionalInt.of(2), grounded.reel.rodDamage);
            assertFalse(grounded.species.isPresent());
            script.assertReads(0, 0, 0);
        }
    }

    @Test
    public void directOrdinaryFishReadsOnlyTheFirstOutcome() {
        for (boolean worm : new boolean[] { false, true }) {
            Script script = new Script(true, true, BlockKind.OTHER);
            Result result = FishingReelFlow.reelIn(1, false, false, worm, script::directOrdinary, script);
            assertFish(result, Species.ORDINARY, worm ? 1 : 0, 1);
            script.assertReads(1, 0, 0);
        }
    }

    @Test
    public void outsideOceanSkipsBlockQueries() {
        Script script = new Script(false, false, BlockKind.OTHER);
        Result result = FishingReelFlow.reelIn(30, false, false, true, script::directOrdinary, script);
        assertFish(result, Species.ORDINARY, 1, 1);
        script.assertReads(1, 1, 0);
    }

    @Test
    public void nearShoreStopsAtTheFirstBlocker() {
        for (BlockKind blocker : new BlockKind[] { BlockKind.DIRT, BlockKind.GRASS, BlockKind.SAND }) {
            Script script = new Script(false, true, blocker);
            Result result = FishingReelFlow.reelIn(1, false, true, false, script::directOrdinary, script);
            assertFish(result, Species.ORDINARY, 0, 2);
            script.assertReads(1, 1, 1);
        }
    }

    @Test
    public void clearOceanGivesOneLargeFishAndGroundOverridesOnlyDamage() {
        for (boolean ground : new boolean[] { false, true }) {
            Script script = new Script(false, true, BlockKind.OTHER);
            Result result = FishingReelFlow.reelIn(59, false, ground, true, script::directOrdinary, script);
            assertFish(result, Species.LARGE, 1, ground ? 2 : 1);
            script.assertReads(1, 1, 4356);
        }
    }

    private static void assertFish(Result result, Species species, int worms, int damage) {
        Requests requests = result.reel.requests.get();
        assertEquals(1, requests.fish);
        assertEquals(1, requests.minExperience);
        assertEquals(6, requests.maxExperience);
        assertEquals(worms, requests.rawWormsToConsume);
        assertEquals(OptionalInt.of(damage), result.reel.rodDamage);
        assertEquals(Optional.of(species), result.species);
    }

    private static final class Script implements FishingSpeciesRules.Environment {

        private final boolean ordinary;
        private final boolean ocean;
        private final BlockKind block;
        private int outcomes;
        private int biomes;
        private int blocks;

        private Script(boolean ordinary, boolean ocean, BlockKind block) {
            this.ordinary = ordinary;
            this.ocean = ocean;
            this.block = block;
        }

        private boolean directOrdinary() {
            outcomes++;
            return ordinary;
        }

        @Override
        public boolean isOcean() {
            assertEquals(1, outcomes);
            assertFalse(ordinary);
            biomes++;
            return ocean;
        }

        @Override
        public BlockKind blockAt(int dx, int dy, int dz) {
            assertEquals(1, biomes);
            assertTrue(ocean);
            assertTrue(dx >= -16 && dx <= 16 && dy >= -3 && dy <= 0 && dz >= -16 && dz <= 16);
            blocks++;
            return block;
        }

        private void assertReads(int expectedOutcomes, int expectedBiomes, int expectedBlocks) {
            assertEquals(expectedOutcomes, outcomes);
            assertEquals(expectedBiomes, biomes);
            assertEquals(expectedBlocks, blocks);
        }
    }
}
