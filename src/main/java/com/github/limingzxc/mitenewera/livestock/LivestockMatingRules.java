package com.github.limingzxc.mitenewera.livestock;

import java.util.Objects;
import java.util.Optional;

import com.github.limingzxc.mitenewera.livestock.LivestockBreedingRules.Birth;
import com.github.limingzxc.mitenewera.livestock.LivestockBreedingRules.Condition;

/** ADV-018: select a compatible mate and check one task update. */
public final class LivestockMatingRules {

    private LivestockMatingRules() {}

    public static final class Parent {

        private final LivestockBreedingRules species;
        private final boolean inLove;
        private final Condition condition;

        public Parent(LivestockBreedingRules species, boolean inLove, Condition condition) {
            this.species = Objects.requireNonNull(species, "species");
            this.inLove = inLove;
            this.condition = Objects.requireNonNull(condition, "condition");
        }
    }

    /** The caller resolves animal identity independently of the parent snapshots. */
    public static final class Observation {

        private final Parent candidate;
        private final boolean sameAnimal;
        private final double distanceSquared;

        public Observation(Parent candidate, boolean sameAnimal, double distanceSquared) {
            this.candidate = Objects.requireNonNull(candidate, "candidate");
            this.sameAnimal = sameAnimal;
            if (!Double.isFinite(distanceSquared) || distanceSquared < 0) {
                throw new IllegalArgumentException("Expected a finite, non-negative squared distance");
            }
            this.distanceSquared = distanceSquared;
        }

        public Parent getCandidate() {
            return candidate;
        }

        public double getDistanceSquared() {
            return distanceSquared;
        }
    }

    private static boolean canMate(Parent first, Parent candidate, boolean sameAnimal) {
        return !sameAnimal && first.species == candidate.species && first.inLove && candidate.inLove;
    }

    /**
     * The caller supplies observations inside this animal's bounding box expanded by eight blocks.
     * Keep the first eligible observation on ties. Birth range applies only in tryMate.
     */
    public static Optional<Observation> findNearestMate(Parent first, Iterable<Observation> observations) {
        Observation nearest = null;
        for (Observation current : observations) {
            if (canMate(first, current.candidate, current.sameAnimal)
                && (nearest == null || current.distanceSquared < nearest.distanceSquared)) {
                nearest = current;
            }
        }
        return Optional.ofNullable(nearest);
    }

    public static Optional<Birth> tryMateNearest(Parent first, Iterable<Observation> observations, int taskUpdates) {
        return tryMateNearest(first, observations, taskUpdates, LivestockMatingRules::tryMate);
    }

    @FunctionalInterface
    interface MatingCheck {

        Optional<Birth> tryMate(Parent first, Parent nearest, boolean sameAnimal, int updates, double distanceSquared);
    }

    static Optional<Birth> tryMateNearest(Parent first, Iterable<Observation> observations, int taskUpdates,
        MatingCheck check) {
        return findNearestMate(first, observations).flatMap(
            mate -> check.tryMate(first, mate.candidate, mate.sameAnimal, taskUpdates, mate.distanceSquared));
    }

    /**
     * The caller resolves identity and effective love, and supplies the update count through
     * update 60. This check neither advances the task nor schedules a retry.
     */
    public static Optional<Birth> tryMate(Parent first, Parent nearest, boolean sameAnimal, int taskUpdates,
        double distanceSquared) {
        return tryMate(
            first,
            nearest,
            sameAnimal,
            taskUpdates,
            distanceSquared,
            LivestockBreedingRules::afterSuccessfulBreeding);
    }

    @FunctionalInterface
    interface Inheritance {

        Birth breed(LivestockBreedingRules species, Condition first, Condition second);
    }

    static Optional<Birth> tryMate(Parent first, Parent nearest, boolean sameAnimal, int taskUpdates,
        double distanceSquared, Inheritance inheritance) {
        if (!canMate(first, nearest, sameAnimal)) {
            return Optional.empty();
        }
        if (taskUpdates == 60 && distanceSquared < 9.0) {
            return Optional.of(inheritance.breed(first.species, first.condition, nearest.condition));
        }
        return Optional.empty();
    }
}
