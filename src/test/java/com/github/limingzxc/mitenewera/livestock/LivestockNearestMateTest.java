package com.github.limingzxc.mitenewera.livestock;

import static com.github.limingzxc.mitenewera.livestock.LivestockBreedingRules.COW;
import static com.github.limingzxc.mitenewera.livestock.LivestockBreedingRules.SHEEP;
import static com.github.limingzxc.mitenewera.livestock.LivestockMatingRules.findNearestMate;
import static com.github.limingzxc.mitenewera.livestock.LivestockMatingRules.tryMateNearest;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import org.junit.Test;

import com.github.limingzxc.mitenewera.livestock.LivestockBreedingRules.Birth;
import com.github.limingzxc.mitenewera.livestock.LivestockBreedingRules.Condition;
import com.github.limingzxc.mitenewera.livestock.LivestockMatingRules.Observation;
import com.github.limingzxc.mitenewera.livestock.LivestockMatingRules.Parent;

public class LivestockNearestMateTest {

    private final Condition a = new Condition(.375f, .875f, .625f);
    private final Condition b = new Condition(.75f, .5f, 1f);
    private final Parent first = new Parent(COW, true, a);
    private final Parent mate = new Parent(COW, true, b);
    private final Observation self = new Observation(new Parent(COW, true, a), true, 0);
    private final Observation otherSpecies = new Observation(new Parent(SHEEP, true, b), false, .25);
    private final Observation notInLove = new Observation(new Parent(COW, false, b), false, .5);
    private int checks;

    @Test
    public void nearestWinsRegardlessOfInputOrder() {
        Observation far = new Observation(new Parent(COW, true, a), false, 8);
        Observation middle = new Observation(new Parent(COW, true, a), false, 4.25);
        Observation near = new Observation(mate, false, 4);
        assertSelected(near, far, near, middle);
        assertSelected(near, near, middle, far);
        assertSelected(near, middle, far, near);
        List<Observation> observations = Arrays.asList(middle, far, near);
        assertBirth(checkOnce(observations, 60, 4).get());
        assertBirth(tryMateNearest(first, observations, 60).get());
    }

    @Test
    public void emptyBoxSkipsMating() {
        assertNoMatch(first, Collections.emptyList());
    }

    @Test
    public void closerIneligibleAnimalsDoNotHideTheMate() {
        Observation valid = new Observation(mate, false, 1);
        List<Observation> observations = Arrays.asList(self, otherSpecies, notInLove, valid);
        Observation chosen = findNearestMate(first, observations).get();
        assertSame(valid, chosen);
        assertSame(mate, chosen.getCandidate());
        assertEquals(1, chosen.getDistanceSquared(), 0);
        assertBirth(tryMateNearest(first, observations, 60).get());
    }

    @Test
    public void noEligibleAnimalSkipsMating() {
        assertNoMatch(first, Arrays.asList(self, otherSpecies, notInLove));
    }

    @Test
    public void initiatorMustAlsoBeInLove() {
        assertNoMatch(new Parent(COW, false, a), Collections.singletonList(new Observation(mate, false, 1)));
    }

    @Test
    public void boxCornersRemainEligibleOutsideBirthRange() {
        // Both observations are in the expanded box, beyond even a radius of eight.
        Observation farther = new Observation(new Parent(COW, true, a), false, 98);
        Observation nearer = new Observation(mate, false, 72);
        assertSelected(nearer, farther, nearer);
        assertFalse(checkOnce(Arrays.asList(farther, nearer), 60, 72).isPresent());
    }

    @Test
    public void update59SelectsButDoesNotBreedAtZeroDistance() {
        Observation distinct = new Observation(mate, false, 0);
        assertSelected(distinct, self, distinct);
        assertFalse(checkOnce(Arrays.asList(self, distinct), 59, 0).isPresent());
        Observation sharedSnapshot = new Observation(first, false, 0);
        assertSelected(sharedSnapshot, self, sharedSnapshot);
    }

    @Test
    public void exactlyNineStillSelectsButDoesNotBreed() {
        Observation boundary = new Observation(mate, false, 9);
        assertSelected(boundary, boundary);
        assertFalse(checkOnce(Collections.singletonList(boundary), 60, 9).isPresent());
    }

    @Test
    public void update60ChecksOnlyTheWinnerAndInheritsEachLowerValue() {
        double distance = Math.nextDown(9.0);
        Observation winner = new Observation(mate, false, distance);
        Observation farther = new Observation(new Parent(COW, true, a), false, 9);
        assertBirth(checkOnce(Arrays.asList(farther, self, winner, notInLove), 60, distance).get());
        for (LivestockBreedingRules species : LivestockBreedingRules.values()) {
            Parent left = new Parent(species, true, a);
            Observation right = new Observation(new Parent(species, true, b), false, distance);
            assertBirth(tryMateNearest(left, Collections.singletonList(right), 60).get());
        }
    }

    @Test
    public void equalDistancesKeepFirstEligibleObservation() {
        Observation one = new Observation(mate, false, .5);
        Observation two = new Observation(new Parent(COW, true, a), false, .5);
        assertSelected(one, notInLove, one, two);
        assertSelected(two, notInLove, two, one);
    }

    @Test
    public void observationRequiresFiniteNonNegativeSquaredDistance() {
        for (double invalid : new double[] { -1, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY }) {
            assertThrows(IllegalArgumentException.class, () -> new Observation(mate, false, invalid));
        }
    }

    private void assertSelected(Observation expected, Observation... observations) {
        assertSame(expected, findNearestMate(first, Arrays.asList(observations)).get());
    }

    private void assertNoMatch(Parent initiator, List<Observation> observations) {
        assertFalse(findNearestMate(initiator, observations).isPresent());
        assertFalse(tryMateNearest(initiator, observations, 60).isPresent());
        assertFalse(
            tryMateNearest(
                initiator,
                observations,
                60,
                (left, right, same, count, distance) -> { throw new AssertionError("No eligible animal to check"); })
                    .isPresent());
    }

    private Optional<Birth> checkOnce(List<Observation> observations, int updates, double expectedDistance) {
        Optional<Birth> result = tryMateNearest(first, observations, updates, (left, right, same, count, distance) -> {
            checks++;
            assertSame(first, left);
            assertSame(mate, right);
            assertFalse(same);
            assertEquals(updates, count);
            assertEquals(expectedDistance, distance, 0);
            return LivestockMatingRules.tryMate(left, right, same, count, distance);
        });
        assertEquals(1, checks);
        assertEquals(result.isPresent(), tryMateNearest(first, observations, updates).isPresent());
        return result;
    }

    private static void assertBirth(Birth birth) {
        assertEquals(16000, birth.getFirstParentAge());
        assertEquals(16000, birth.getSecondParentAge());
        assertEquals(-64000, birth.getYoungAge());
        Condition young = birth.getYoungCondition();
        assertEquals(.375f, young.getFood(), 0);
        assertEquals(.5f, young.getWater(), 0);
        assertEquals(.625f, young.getFreedom(), 0);
    }
}
