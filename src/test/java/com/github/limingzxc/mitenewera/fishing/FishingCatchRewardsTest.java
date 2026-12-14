package com.github.limingzxc.mitenewera.fishing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.IntSupplier;

import org.junit.Test;

import com.github.limingzxc.mitenewera.fishing.FishingReelRules.Requests;
import com.github.limingzxc.mitenewera.fishing.FishingReelRules.Result;
import com.github.limingzxc.mitenewera.fishing.FishingSpeciesRules.BlockKind;
import com.github.limingzxc.mitenewera.fishing.FishingSpeciesRules.Environment;
import com.github.limingzxc.mitenewera.fishing.FishingSpeciesRules.Species;

/** G03-36 / ADV-022. Each source has its own counter, independent of the other source's read order. */
public class FishingCatchRewardsTest {

    @Test
    public void index79NeedsNoEnvironmentAndKeepsMinimumXp() {
        Result reel = FishingReelRules.reelIn(1, false, false, false);
        assertCatch(reel, 79, 1, null, Species.ORDINARY, 0, 1);
    }

    @Test
    public void index80InClearOceanKeepsMaximumXpWormAndGroundDamage() {
        Result reel = FishingReelRules.reelIn(59, false, true, true);
        assertCatch(reel, 80, 6, ocean(BlockKind.OTHER), Species.LARGE, 1, 2);
    }

    @Test
    public void oceanBlockersChangeOnlyTheSpecies() {
        for (BlockKind blocker : new BlockKind[] { BlockKind.DIRT, BlockKind.GRASS, BlockKind.SAND }) {
            Result reel = FishingReelRules.reelIn(1, false, false, true);
            assertCatch(reel, 99, 4, ocean(blocker), Species.ORDINARY, 1, 1);
        }
    }

    private static Environment ocean(BlockKind boundary) {
        return new Environment() {

            @Override
            public boolean isOcean() {
                return true;
            }

            @Override
            public BlockKind blockAt(int dx, int dy, int dz) {
                return dx == -16 && dy == -3 && dz == 16 ? boundary : BlockKind.OTHER;
            }
        };
    }

    @Test
    public void outsideOceanKeepsOrdinaryFishWithoutScanningBlocks() {
        Environment inland = new Environment() {

            @Override
            public boolean isOcean() {
                return false;
            }

            @Override
            public BlockKind blockAt(int dx, int dy, int dz) {
                throw new AssertionError("No ocean scan expected");
            }
        };
        Result reel = FishingReelRules.reelIn(1, false, true, false);
        assertCatch(reel, 80, 3, inland, Species.ORDINARY, 0, 2);
    }

    private static void assertCatch(Result reel, int index, int amount, Environment water, Species species, int worms,
        int damage) {
        Draw sample = new Draw(index);
        Draw xp = new Draw(amount);
        FishingCatchRewards rewards = FishingCatchRewards.resolve(reel, sample, xp, water);
        assertSame(reel, rewards.reel);
        assertEquals(Optional.of(species), rewards.species);
        assertEquals(OptionalInt.of(amount), rewards.experience);
        assertEquals(1, sample.reads);
        assertEquals(1, xp.reads);
        Requests requests = rewards.reel.requests.get();
        assertEquals(1, requests.fish);
        assertEquals(1, requests.minExperience);
        assertEquals(6, requests.maxExperience);
        assertEquals(worms, requests.rawWormsToConsume);
        assertEquals(OptionalInt.of(damage), rewards.reel.rodDamage);
    }

    @Test
    public void emptyReelsRequestZeroWithoutEitherDraw() {
        for (int ticks : new int[] { -1, 0 }) {
            assertEmpty(FishingReelRules.reelIn(ticks, false, false, true), OptionalInt.empty());
            assertEmpty(FishingReelRules.reelIn(ticks, true, false, true), OptionalInt.of(3));
            assertEmpty(FishingReelRules.reelIn(ticks, true, true, true), OptionalInt.of(2));
        }
    }

    private static void assertEmpty(Result reel, OptionalInt damage) {
        FishingCatchRewards rewards = resolveWithoutDraws(reel);
        assertEquals(OptionalInt.of(0), rewards.experience);
        assertEquals(0, rewards.reel.requests.get().fish);
        assertEquals(0, rewards.reel.requests.get().rawWormsToConsume);
        assertEquals(damage, rewards.reel.rodDamage);
    }

    @Test
    public void conflictStaysUnresolvedEvenWhenGroundDeterminesDamage() {
        for (boolean ground : new boolean[] { false, true }) {
            Result reel = FishingReelRules.reelIn(1, true, ground, true);
            FishingCatchRewards rewards = resolveWithoutDraws(reel);
            assertFalse(rewards.experience.isPresent());
            assertFalse(rewards.reel.requests.isPresent());
            assertEquals(ground ? OptionalInt.of(2) : OptionalInt.empty(), rewards.reel.rodDamage);
        }
    }

    private static FishingCatchRewards resolveWithoutDraws(Result reel) {
        Draw sample = new Draw(80);
        Draw xp = new Draw(5);
        FishingCatchRewards rewards = FishingCatchRewards.resolve(reel, sample, xp, null);
        assertSame(reel, rewards.reel);
        assertFalse(rewards.species.isPresent());
        assertEquals(0, sample.reads);
        assertEquals(0, xp.reads);
        return rewards;
    }

    @Test
    public void invalidSpeciesIndexIsRejectedWithoutRetry() {
        for (int index : new int[] { Integer.MIN_VALUE, -1, 100, Integer.MAX_VALUE }) {
            assertRejected(index, 1);
        }
    }

    @Test
    public void invalidExperienceIsRejectedWithoutRetry() {
        for (int amount : new int[] { Integer.MIN_VALUE, 0, 7, Integer.MAX_VALUE }) {
            assertRejected(80, amount);
        }
    }

    private static void assertRejected(int index, int amount) {
        Result reel = FishingReelRules.reelIn(1, false, false, true);
        Draw sample = new Draw(index);
        Draw xp = new Draw(amount);
        assertThrows(
            IllegalArgumentException.class,
            () -> FishingCatchRewards.resolve(reel, sample, xp, ocean(BlockKind.OTHER)));
        assertEquals(1, sample.reads);
        assertEquals(1, xp.reads);
    }

    @Test
    public void missingInputsAreRejectedBeforeAnyDrawForACatch() {
        Result reel = FishingReelRules.reelIn(1, false, false, true);
        Draw sample = new Draw(79);
        Draw xp = new Draw(6);
        assertThrows(IllegalArgumentException.class, () -> FishingCatchRewards.resolve(null, sample, xp, null));
        assertThrows(IllegalArgumentException.class, () -> FishingCatchRewards.resolve(reel, null, xp, null));
        assertThrows(IllegalArgumentException.class, () -> FishingCatchRewards.resolve(reel, sample, null, null));
        assertEquals(0, sample.reads);
        assertEquals(0, xp.reads);
    }

    @Test
    public void emptyAndUnresolvedReelsNeedNoSources() {
        Result empty = FishingReelRules.reelIn(0, false, false, false);
        Result conflict = FishingReelRules.reelIn(1, true, false, false);
        assertEquals(OptionalInt.of(0), FishingCatchRewards.resolve(empty, null, null, null).experience);
        assertFalse(FishingCatchRewards.resolve(conflict, null, null, null).experience.isPresent());
    }

    private static final class Draw implements IntSupplier {

        private final int value;
        private int reads;

        private Draw(int value) {
            this.value = value;
        }

        @Override
        public int getAsInt() {
            reads++;
            return value;
        }
    }
}
