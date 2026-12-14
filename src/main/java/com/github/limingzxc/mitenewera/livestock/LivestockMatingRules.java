package com.github.limingzxc.mitenewera.livestock;

import java.util.Objects;
import java.util.Optional;

import com.github.limingzxc.mitenewera.livestock.LivestockBreedingRules.Birth;
import com.github.limingzxc.mitenewera.livestock.LivestockBreedingRules.Condition;

/** ADV-018: one check against the nearest candidate supplied by the caller. */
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
        if (sameAnimal || first.species != nearest.species || !first.inLove || !nearest.inLove) {
            return Optional.empty();
        }
        if (taskUpdates == 60 && distanceSquared < 9.0) {
            return Optional.of(inheritance.breed(first.species, first.condition, nearest.condition));
        }
        return Optional.empty();
    }
}
