package com.github.limingzxc.mitenewera.player.metabolism;

/** SURV-001/012..014 only: queries and the hunger-addition/exchange phase, not a complete FoodStats tick. */
public final class FoodMetabolismRules {

    private FoodMetabolismRules() {}

    public enum Rain {

        NONE(0.0f),
        ORDINARY(0.25f),
        THUNDER(0.5f);

        private final float wetness;

        Rain(float wetness) {
            this.wetness = wetness;
        }
    }

    public enum Water {

        NONE(0.0f),
        FEET(0.25f),
        ABOVE_FEET(0.5f);

        private final float wetness;

        Water(float wetness) {
            this.wetness = wetness;
        }
    }

    public static boolean isHungry(int satiation) {
        return satiation == 0;
    }

    public static boolean isStarving(int nutrition) {
        return nutrition == 0;
    }

    public static boolean hasFoodEnergy(int satiation, int nutrition) {
        return (long) satiation + nutrition != 0L;
    }

    /** The caller supplies weather/climate facts and malnourishment after this update's nutrient decay. */
    public static float hungerMultiplier(Rain rain, Water water, boolean freezing, boolean hot, boolean malnourished) {
        if (rain == null || water == null) {
            throw new IllegalArgumentException("Rain and water facts are required");
        }
        float wet = Math.max(rain.wetness, water.wetness);
        if (rain == Rain.ORDINARY && water == Water.FEET) {
            wet += 0.125f;
        }
        if (freezing) {
            wet *= 2.0f;
        } else if (hot) {
            wet = 0.0f;
        }
        return 1.0f + wet + (malnourished ? 0.5f : 0.0f);
    }

    /** Exemption combines creative/disableDamage/ghost/tournament facts at the calling boundary. */
    public static float addHunger(float current, float amount, float globalRate, boolean exempt) {
        requireFinite(current, "Hunger");
        requireFinite(amount, "Hunger amount");
        requireFinite(globalRate, "Global hunger rate");
        if (exempt) {
            return current;
        }
        float result = Math.min(current + amount * globalRate, 40.0f);
        requireFinite(result, "Resulting hunger");
        return result;
    }

    /**
     * Runs only base hunger addition, nutrition-only addition and at most one food exchange. updateExempt
     * represents the early return for ghost/tournament exemption/dead/health<=0. It differs from disableDamage,
     * which suppresses new main hunger but does not skip this entire phase. Bed/heal/starve stages follow elsewhere.
     */
    public static HungerStep stepHunger(int satiation, int nutrition, float hunger, float nutritionOnlyHunger,
        float baseMultiplier, float globalRate, boolean creative, boolean disableDamage, boolean updateExempt) {
        requireFinite(hunger, "Hunger");
        requireFinite(nutritionOnlyHunger, "Nutrition-only hunger");
        requireFinite(baseMultiplier, "Base multiplier");
        requireFinite(globalRate, "Global hunger rate");
        if (updateExempt) {
            return new HungerStep(satiation, nutrition, hunger, nutritionOnlyHunger);
        }
        hunger = addHunger(hunger, 0.002f * baseMultiplier, globalRate, creative || disableDamage);
        if (!creative) {
            nutritionOnlyHunger += 0.002f * 0.25f;
            requireFinite(nutritionOnlyHunger, "Resulting nutrition-only hunger");
        }
        if (hunger >= 4.0f) {
            hunger -= 4.0f;
            if (satiation > 0 || nutrition > 0) {
                if (satiation < 1 || (nutritionOnlyHunger + 0.001f >= 4.0f && nutrition > 0)) {
                    nutrition--;
                    nutritionOnlyHunger = 0.0f;
                } else {
                    satiation--;
                }
            }
        }
        return new HungerStep(satiation, nutrition, hunger, nutritionOnlyHunger);
    }

    private static void requireFinite(float value, String name) {
        if (Float.isNaN(value) || Float.isInfinite(value)) {
            throw new IllegalArgumentException(name + " must be finite");
        }
    }

    public static final class HungerStep {

        private final int satiation;
        private final int nutrition;
        private final float hunger;
        private final float nutritionOnlyHunger;

        private HungerStep(int satiation, int nutrition, float hunger, float nutritionOnlyHunger) {
            this.satiation = satiation;
            this.nutrition = nutrition;
            this.hunger = hunger;
            this.nutritionOnlyHunger = nutritionOnlyHunger;
        }

        public int getSatiation() {
            return satiation;
        }

        public int getNutrition() {
            return nutrition;
        }

        public float getHunger() {
            return hunger;
        }

        public float getNutritionOnlyHunger() {
            return nutritionOnlyHunger;
        }
    }
}
