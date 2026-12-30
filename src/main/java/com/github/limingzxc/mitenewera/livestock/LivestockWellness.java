package com.github.limingzxc.mitenewera.livestock;

/** ADV-016 predicates for a single snapshot of the three livestock conditions. */
public final class LivestockWellness {

    private static final float WELLNESS_THRESHOLD = .25f;
    private static final float NEED_THRESHOLD = .5f;
    private static final float VERY_THRESHOLD = .25f;
    private static final float DESPERATE_THRESHOLD = .05f;

    private final float food;
    private final float water;
    private final float freedom;

    public LivestockWellness(float food, float water, float freedom) {
        this.food = requireUnitInterval(food, "food");
        this.water = requireUnitInterval(water, "water");
        this.freedom = requireUnitInterval(freedom, "freedom");
    }

    private static float requireUnitInterval(float value, String name) {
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

    public boolean isWell() {
        return Math.min(food, Math.min(water, freedom)) >= WELLNESS_THRESHOLD;
    }

    public boolean isHungry() {
        return food < NEED_THRESHOLD;
    }

    public boolean isVeryHungry() {
        return food < VERY_THRESHOLD;
    }

    public boolean isDesperatelyHungry() {
        return food < DESPERATE_THRESHOLD;
    }

    public boolean isThirsty() {
        return water < NEED_THRESHOLD;
    }

    public boolean isVeryThirsty() {
        return water < VERY_THRESHOLD;
    }

    public boolean isDesperatelyThirsty() {
        return water < DESPERATE_THRESHOLD;
    }
}
