package com.github.limingzxc.mitenewera.fishing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Random;

import org.junit.Test;

import com.github.limingzxc.mitenewera.fishing.FishingBiteRules.Facts;
import com.github.limingzxc.mitenewera.fishing.FishingBiteToReelFlow.RewardResult;
import com.github.limingzxc.mitenewera.fishing.FishingReelRules.Requests;
import com.github.limingzxc.mitenewera.fishing.FishingSpeciesRules.BlockKind;
import com.github.limingzxc.mitenewera.fishing.FishingSpeciesRules.Species;
import com.github.limingzxc.mitenewera.fishing.FishingWaterRules.Cell;
import com.github.limingzxc.mitenewera.fishing.FishingWaterRules.Kind;

/** G03-42 / ADV-020 through ADV-022. Observe one check, the immediate reel and both independent reward inputs. */
public class FishingBiteToReelRewardsTest {

    private static final Facts NO_WORM = new Facts(5500, false, false, false, false, 0, false);
    private static final Facts WORM = new Facts(5500, false, false, false, false, 0, true);

    @Test
    public void ineligibleWaterSkipsProbabilityAndRewards() {
        Attempt dry = new Attempt();
        dry.hook = Kind.OTHER;
        assertEmpty(dry.run(WORM, false, true), OptionalInt.empty());
        dry.assertReads(0, 0);

        Attempt blocked = new Attempt(0, 0, 6);
        blocked.reachable = false;
        assertEmpty(blocked.run(WORM, true, true), OptionalInt.of(2));
        blocked.assertReads(0, 0, 7, 4, 7);
    }

    @Test
    public void missSkipsWindowAndRewards() {
        Attempt miss = new Attempt(0, 0, 6, 299);
        assertEmpty(miss.run(WORM, false, true), OptionalInt.empty());
        miss.assertReads(0, 0, 7, 4, 7, 300);
    }

    @Test
    public void minimumWindowUsesReelWormAndEachConcreteXp() {
        for (int xp = 1; xp <= 6; xp++) {
            Attempt direct = new Attempt(0, 0, 6, 0, 0);
            direct.index = 79;
            direct.xp = xp;
            assertCatch(direct.run(NO_WORM, false, true), 30, Species.ORDINARY, xp, 1, 1);
            direct.assertReads(1, 0, 7, 4, 7, 600, 30);
        }
    }

    @Test
    public void maximumWindowOutsideOceanConsumesNoEarlierWorm() {
        Attempt inland = new Attempt(0, 0, 6, 0, 29);
        inland.ocean = false;
        inland.xp = 3;
        assertCatch(inland.run(WORM, false, false), 59, Species.ORDINARY, 3, 0, 1);
        inland.assertReads(1, 1, 7, 4, 7, 300, 30);
    }

    @Test
    public void oceanBlockerKeepsOrdinaryFish() {
        for (BlockKind blocker : new BlockKind[] { BlockKind.DIRT, BlockKind.GRASS, BlockKind.SAND }) {
            Attempt shore = new Attempt(0, 0, 6, 0, 0);
            shore.index = 99;
            shore.xp = 4;
            shore.boundary = blocker;
            assertCatch(shore.run(NO_WORM, false, false), 30, Species.ORDINARY, 4, 0, 1);
            assertTrue(shore.boundaryRead);
            shore.assertReads(1, 1, 7, 4, 7, 600, 30);
        }
    }

    @Test
    public void clearOceanCatchKeepsRewardsWhenGrounded() {
        for (boolean grounded : new boolean[] { false, true }) {
            Attempt clear = new Attempt(0, 0, 6, 0, 29);
            assertCatch(clear.run(WORM, grounded, true), 59, Species.LARGE, 6, 1, grounded ? 2 : 1);
            clear.assertReads(1, 1, 7, 4, 7, 300, 30);
        }
    }

    @Test
    public void invalidRewardSamplesAreNotRetried() {
        for (boolean badIndex : new boolean[] { false, true }) {
            Attempt invalid = new Attempt(0, 0, 6, 0, 0);
            invalid.index = badIndex ? 100 : 79;
            invalid.xp = badIndex ? 1 : 7;
            assertThrows(IllegalArgumentException.class, () -> invalid.run(NO_WORM, false, true));
            invalid.assertReads(1, 0, 7, 4, 7, 600, 30);
        }
    }

    private static void assertEmpty(RewardResult result, OptionalInt damage) {
        assertEquals(OptionalInt.empty(), result.initialWindow);
        assertEquals(Optional.empty(), result.rewards.species);
        assertEquals(OptionalInt.of(0), result.rewards.experience);
        assertEquals(damage, result.rewards.reel.rodDamage);
        Requests requests = result.rewards.reel.requests.get();
        assertEquals(0, requests.fish);
        assertEquals(0, requests.minExperience);
        assertEquals(0, requests.maxExperience);
        assertEquals(0, requests.rawWormsToConsume);
    }

    private static void assertCatch(RewardResult result, int ticks, Species species, int xp, int worms, int damage) {
        assertEquals(OptionalInt.of(ticks), result.initialWindow);
        assertEquals(Optional.of(species), result.rewards.species);
        assertEquals(OptionalInt.of(xp), result.rewards.experience);
        assertEquals(OptionalInt.of(damage), result.rewards.reel.rodDamage);
        Requests requests = result.rewards.reel.requests.get();
        assertEquals(1, requests.fish);
        assertEquals(1, requests.minExperience);
        assertEquals(6, requests.maxExperience);
        assertEquals(worms, requests.rawWormsToConsume);
    }

    private static final class Attempt extends Random
        implements FishingWaterRules.Environment, FishingSpeciesRules.Environment {

        private static final long serialVersionUID = 1L;
        private final List<Integer> bounds = new ArrayList<>();
        private final int[] draws;
        private Kind hook = Kind.FULL_WATER;
        private boolean reachable = true;
        private boolean ocean = true;
        private BlockKind boundary = BlockKind.OTHER;
        private boolean boundaryRead;
        private int index = 80;
        private int xp = 6;
        private int speciesReads;
        private int xpReads;
        private int oceanReads;
        private int blockReads;

        private Attempt(int... draws) {
            this.draws = draws;
        }

        private RewardResult run(Facts facts, boolean grounded, boolean worm) {
            return FishingBiteToReelFlow
                .checkThenReelWithRewards(this, facts, this, grounded, worm, this::speciesIndex, this::xpAmount, this);
        }

        @Override
        public Cell cellAt(int dx, int dy, int dz) {
            if (dx == 0 && dy == 0 && dz == 0) return new Cell(hook, 0);
            if (dx == 0 && dy == 1 && dz == 0) return new Cell(Kind.AIR, 0);
            assertTrue(dx == -3 && dy == -3 && dz == 3);
            return new Cell(Kind.STILL_WATER, 8);
        }

        @Override
        public boolean isReachableFromHook(int dx, int dy, int dz) {
            assertTrue(dx == -3 && dy == -3 && dz == 3);
            return reachable;
        }

        @Override
        public int nextInt(int bound) {
            assertTrue("Unexpected bite or window draw", bounds.size() < draws.length);
            bounds.add(bound);
            return draws[bounds.size() - 1];
        }

        private int speciesIndex() {
            assertEquals(5, bounds.size());
            speciesReads++;
            return index;
        }

        private int xpAmount() {
            assertEquals(5, bounds.size());
            xpReads++;
            return xp;
        }

        @Override
        public boolean isOcean() {
            oceanReads++;
            return ocean;
        }

        @Override
        public BlockKind blockAt(int dx, int dy, int dz) {
            blockReads++;
            if (dx == 16 && dy == 0 && dz == 16) {
                boundaryRead = true;
                return boundary;
            }
            return BlockKind.OTHER;
        }

        private void assertReads(int samples, int biomes, Integer... expectedBounds) {
            assertEquals(Arrays.asList(expectedBounds), bounds);
            assertEquals(samples, speciesReads);
            assertEquals(samples, xpReads);
            assertEquals(biomes, oceanReads);
            if (biomes == 0 || !ocean) assertEquals(0, blockReads);
            else if (boundary == BlockKind.OTHER) assertEquals(4356, blockReads);
        }
    }
}
