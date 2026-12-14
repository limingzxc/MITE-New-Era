package com.github.limingzxc.mitenewera.livestock;

import java.util.Objects;

/** ADV-018: immediate results only. The caller has already established successful breeding. */
public enum LivestockBreedingRules {

    COW,
    SHEEP,
    CHICKEN,
    PIG;

    public Birth afterSuccessfulBreeding(Condition first, Condition second) {
        Objects.requireNonNull(first, "first parent");
        Objects.requireNonNull(second, "second parent");
        return new Birth(
            new Condition(
                Math.min(first.food, second.food),
                Math.min(first.water, second.water),
                Math.min(first.freedom, second.freedom)));
    }

    public static final class Condition {

        private final float food;
        private final float water;
        private final float freedom;

        public Condition(float food, float water, float freedom) {
            this.food = checkedValue(food, "food");
            this.water = checkedValue(water, "water");
            this.freedom = checkedValue(freedom, "freedom");
        }

        private static float checkedValue(float value, String name) {
            if (!(value >= 0f && value <= 1f)) {
                throw new IllegalArgumentException(name + " must be in [0, 1]");
            }
            return value;
        }

        public float getFood() {
            return food;
        }

        public float getWater() {
            return water;
        }

        public float getFreedom() {
            return freedom;
        }
    }

    public static final class Birth {

        private static final int PARENT_AGE = 16000;
        private final Condition youngCondition;

        private Birth(Condition youngCondition) {
            this.youngCondition = youngCondition;
        }

        public int getFirstParentAge() {
            return PARENT_AGE;
        }

        public int getSecondParentAge() {
            return PARENT_AGE;
        }

        public int getYoungAge() {
            return -64000;
        }

        public Condition getYoungCondition() {
            return youngCondition;
        }
    }
}
