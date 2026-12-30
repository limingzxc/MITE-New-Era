package com.github.limingzxc.mitenewera.fishing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

import java.util.OptionalInt;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntSupplier;

import org.junit.Test;

import com.github.limingzxc.mitenewera.fishing.FishingReelRules.Requests;
import com.github.limingzxc.mitenewera.fishing.FishingReelRules.Result;

/** G03-34 / ADV-022. Each input is the result of a single, already completed reel. */
public class FishingReelExperienceTest {

    @Test
    public void catchRequestsEachSuppliedAmountOnceIncludingBothBounds() {
        for (int xp = 1; xp <= 6; xp++) {
            assertCatch(FishingReelRules.reelIn(1, false, false, false), xp, 0, 1);
            assertCatch(FishingReelRules.reelIn(1, false, false, true), xp, 1, 1);
        }
    }

    @Test
    public void groundedCatchKeepsTheWormAndXpRequestsWithDamageTwo() {
        for (int xp = 1; xp <= 6; xp++) {
            assertCatch(FishingReelRules.reelIn(59, false, true, false), xp, 0, 2);
            assertCatch(FishingReelRules.reelIn(59, false, true, true), xp, 1, 2);
        }
    }

    private static void assertCatch(Result reel, int xp, int worms, int damage) {
        AtomicInteger reads = new AtomicInteger();
        FishingReelExperience result = FishingReelExperience.resolve(reel, source(xp, reads));
        assertSame(reel, result.reel);
        assertEquals(OptionalInt.of(xp), result.experience);
        assertEquals(1, reads.get());
        Requests requests = result.reel.requests.get();
        assertEquals(1, requests.fish);
        assertEquals(1, requests.minExperience);
        assertEquals(6, requests.maxExperience);
        assertEquals(worms, requests.rawWormsToConsume);
        assertEquals(OptionalInt.of(damage), result.reel.rodDamage);
    }

    @Test
    public void closedWindowRequestsZeroWithoutReadingEvenWithAnEntityOrGround() {
        for (int ticks : new int[] { -1, 0 }) {
            assertEmpty(FishingReelRules.reelIn(ticks, false, false, true), OptionalInt.empty());
            assertEmpty(FishingReelRules.reelIn(ticks, true, false, true), OptionalInt.of(3));
            assertEmpty(FishingReelRules.reelIn(ticks, false, true, true), OptionalInt.of(2));
            assertEmpty(FishingReelRules.reelIn(ticks, true, true, true), OptionalInt.of(2));
        }
    }

    private static void assertEmpty(Result reel, OptionalInt damage) {
        FishingReelExperience result = resolveWithoutRead(reel);
        assertEquals(OptionalInt.of(0), result.experience);
        Requests requests = result.reel.requests.get();
        assertEquals(0, requests.fish);
        assertEquals(0, requests.minExperience);
        assertEquals(0, requests.maxExperience);
        assertEquals(0, requests.rawWormsToConsume);
        assertEquals(damage, result.reel.rodDamage);
    }

    @Test
    public void entityInOpenWindowLeavesXpUnresolvedEvenWhenGroundFixesDamage() {
        for (boolean ground : new boolean[] { false, true }) {
            Result reel = FishingReelRules.reelIn(1, true, ground, true);
            FishingReelExperience result = resolveWithoutRead(reel);
            assertFalse(result.experience.isPresent());
            assertFalse(result.reel.requests.isPresent());
            assertEquals(ground ? OptionalInt.of(2) : OptionalInt.empty(), result.reel.rodDamage);
        }
    }

    private static FishingReelExperience resolveWithoutRead(Result reel) {
        AtomicInteger reads = new AtomicInteger();
        FishingReelExperience result = FishingReelExperience.resolve(reel, source(4, reads));
        assertSame(reel, result.reel);
        assertEquals(0, reads.get());
        return result;
    }

    @Test
    public void invalidAmountsAreRejectedAfterOneReadWithoutRetryOrClamping() {
        for (int xp : new int[] { Integer.MIN_VALUE, -1, 0, 7, Integer.MAX_VALUE }) {
            Result reel = FishingReelRules.reelIn(1, false, false, true);
            AtomicInteger reads = new AtomicInteger();
            assertThrows(IllegalArgumentException.class, () -> FishingReelExperience.resolve(reel, source(xp, reads)));
            assertEquals(1, reads.get());
        }
    }

    @Test
    public void missingReelIsRejectedBeforeReading() {
        AtomicInteger reads = new AtomicInteger();
        assertThrows(IllegalArgumentException.class, () -> FishingReelExperience.resolve(null, source(1, reads)));
        assertEquals(0, reads.get());
    }

    @Test
    public void onlyACatchRequiresASource() {
        Result caught = FishingReelRules.reelIn(1, false, false, false);
        assertThrows(IllegalArgumentException.class, () -> FishingReelExperience.resolve(caught, null));
        Result empty = FishingReelRules.reelIn(0, false, false, false);
        assertEquals(OptionalInt.of(0), FishingReelExperience.resolve(empty, null).experience);
        Result unresolved = FishingReelRules.reelIn(1, true, false, false);
        assertFalse(FishingReelExperience.resolve(unresolved, null).experience.isPresent());
    }

    private static IntSupplier source(int xp, AtomicInteger reads) {
        return () -> {
            reads.incrementAndGet();
            return xp;
        };
    }
}
