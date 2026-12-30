package com.github.limingzxc.mitenewera.livestock;

import static com.github.limingzxc.mitenewera.livestock.LivestockBreedingRules.COW;
import static com.github.limingzxc.mitenewera.livestock.LivestockBreedingRules.SHEEP;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;

import org.junit.Test;

import com.github.limingzxc.mitenewera.livestock.LivestockBreedingRules.Birth;
import com.github.limingzxc.mitenewera.livestock.LivestockBreedingRules.Condition;
import com.github.limingzxc.mitenewera.livestock.LivestockMatingRules.Parent;

public class LivestockMatingRulesTest {

    private final Condition a = new Condition(.375f, .875f, .625f);
    private final Condition b = new Condition(.75f, .5f, 1f);
    private final Parent first = new Parent(COW, true, a);
    private final Parent nearest = new Parent(COW, true, b);
    private int calls;
    private Birth inherited;

    @Test
    public void update59IsTooEarlyEvenAtZeroDistance() {
        assertNoBirth(first, nearest, false, 59, 0);
    }

    @Test
    public void update60JustInsideRangeDelegatesOnceWithBothSnapshots() {
        Birth birth = LivestockMatingRules.tryMate(first, nearest, false, 60, Math.nextDown(9.0), this::recordBirth)
            .get();
        assertEquals(1, calls);
        assertSame(inherited, birth);
        assertBirth(birth);
    }

    @Test
    public void squaredDistanceAtOrAboveNineIsTooFar() {
        assertNoBirth(first, nearest, false, 60, 9.0);
        assertNoBirth(first, nearest, false, 60, Math.nextUp(9.0));
    }

    @Test
    public void sameAnimalIsRejectedEvenWithSeparateSnapshots() {
        assertNoBirth(first, nearest, true, 60, 0);
    }

    @Test
    public void differentSpeciesCannotMate() {
        assertNoBirth(first, new Parent(SHEEP, true, b), false, 60, 1);
    }

    @Test
    public void firstParentMustBeInLove() {
        assertNoBirth(new Parent(COW, false, a), nearest, false, 60, 1);
    }

    @Test
    public void nearestParentMustBeInLove() {
        assertNoBirth(first, new Parent(COW, false, b), false, 60, 1);
    }

    @Test
    public void neitherParentInLoveCannotMate() {
        assertNoBirth(new Parent(COW, false, a), new Parent(COW, false, b), false, 60, 1);
    }

    @Test
    public void swappingParentsPreservesAgesAndEachLowerValueForEverySpecies() {
        for (LivestockBreedingRules species : LivestockBreedingRules.values()) {
            Parent left = new Parent(species, true, a);
            Parent right = new Parent(species, true, b);
            assertBirth(
                LivestockMatingRules.tryMate(left, right, false, 60, 4)
                    .get());
            assertBirth(
                LivestockMatingRules.tryMate(right, left, false, 60, 4)
                    .get());
        }
    }

    private void assertNoBirth(Parent left, Parent right, boolean sameAnimal, int updates, double distanceSquared) {
        assertFalse(
            LivestockMatingRules.tryMate(left, right, sameAnimal, updates, distanceSquared)
                .isPresent());
        assertFalse(
            LivestockMatingRules.tryMate(left, right, sameAnimal, updates, distanceSquared, this::recordBirth)
                .isPresent());
        assertEquals(0, calls);
    }

    private Birth recordBirth(LivestockBreedingRules species, Condition left, Condition right) {
        calls++;
        assertSame(COW, species);
        assertSame(a, left);
        assertSame(b, right);
        inherited = species.afterSuccessfulBreeding(left, right);
        return inherited;
    }

    private static void assertBirth(Birth birth) {
        assertEquals(16000, birth.getFirstParentAge());
        assertEquals(16000, birth.getSecondParentAge());
        assertEquals(-64000, birth.getYoungAge());
        assertEquals(
            .375f,
            birth.getYoungCondition()
                .getFood(),
            0f);
        assertEquals(
            .5f,
            birth.getYoungCondition()
                .getWater(),
            0f);
        assertEquals(
            .625f,
            birth.getYoungCondition()
                .getFreedom(),
            0f);
    }
}
