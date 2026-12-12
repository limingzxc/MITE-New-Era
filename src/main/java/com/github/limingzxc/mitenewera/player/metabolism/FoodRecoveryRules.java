package com.github.limingzxc.mitenewera.player.metabolism;

/**
 * SURV-015/016/030: the FoodStats phases after the single hunger exchange. Returned healing and starvation
 * damage are requests for the owning host, not direct health changes or evidence of a full player tick.
 */
public final class FoodRecoveryRules {

    private FoodRecoveryRules() {}

    /** The caller must supply the food and progress values after this update's hunger exchange. */
    public static RecoveryStep step(State state, Context context) {
        if (state == null || context == null) {
            throw new IllegalArgumentException("State and context are required");
        }
        float hunger = state.hunger;
        float nutritionOnlyHunger = state.nutritionOnlyHunger;
        float healProgress = state.healProgress;
        float starveProgress = state.starveProgress;
        if (context.updateExempt || state.health <= 0.0f) {
            return new RecoveryStep(hunger, nutritionOnlyHunger, healProgress, starveProgress, 0, 0);
        }

        if (context.inBed && context.onHitList) {
            hunger = FoodMetabolismRules.addHunger(hunger, 0.002f * 20.0f, context.globalRate, context.hungerExempt);
        }
        int healing = 0;
        int starvationDamage = 0;
        if (state.nutrition == 0) {
            healProgress = 0.0f;
            starveProgress += 0.002f;
            requireFinite(starveProgress, "Resulting starvation progress");
            if (starveProgress >= 1.0f) {
                starveProgress -= 1.0f;
                nutritionOnlyHunger = 0.0f;
                if (state.health > 10.0f || context.difficulty >= 3
                    || (state.health > 1.0f && context.difficulty >= 2)) {
                    starvationDamage = 1;
                }
            }
        } else {
            healProgress += healingIncrement(state.nutrition, context);
            requireFinite(healProgress, "Resulting healing progress");
            starveProgress = 0.0f;
            if (context.naturalRegeneration && state.health > 0.0f && state.health < state.maxHealth) {
                if (healProgress >= 1.0f) {
                    healing = 1;
                    hunger = FoodMetabolismRules.addHunger(hunger, 1.0f, context.globalRate, context.hungerExempt);
                    healProgress -= 1.0f;
                }
            } else {
                healProgress = 0.0f;
            }
        }
        return new RecoveryStep(hunger, nutritionOnlyHunger, healProgress, starveProgress, healing, starvationDamage);
    }

    /** SURV-017 is an independent EntityPlayer entry, with no food requirement or hunger fee here. */
    public static int peacefulHealingRequest(int difficulty, int ticksExisted, boolean naturalRegeneration,
        float health, float maxHealth) {
        requireFinite(health, "Health");
        requireFinite(maxHealth, "Maximum health");
        return difficulty == 0 && health < maxHealth && naturalRegeneration && (ticksExisted % 20) * 12 == 0 ? 1 : 0;
    }

    private static float healingIncrement(int nutrition, Context context) {
        float increment = 0.0004f + 0.00002f * nutrition;
        increment *= context.malnourished ? 0.25f : 1.0f;
        increment *= context.inBed ? 4.0f : 1.0f;
        increment *= 1.0f + 0.5f * context.regenerationLevel;
        requireFinite(increment, "Healing increment");
        return increment;
    }

    private static void requireFinite(float value, String name) {
        if (Float.isNaN(value) || Float.isInfinite(value)) {
            throw new IllegalArgumentException(name + " must be finite");
        }
    }

    /** Immutable borrowed values; no second player-state authority is stored by this rule. */
    public static final class State {

        private final int nutrition;
        private final float hunger;
        private final float nutritionOnlyHunger;
        private final float healProgress;
        private final float starveProgress;
        private final float health;
        private final float maxHealth;

        public State(int nutrition, float hunger, float nutritionOnlyHunger, float healProgress, float starveProgress,
            float health, float maxHealth) {
            requireFinite(hunger, "Hunger");
            requireFinite(nutritionOnlyHunger, "Nutrition-only hunger");
            requireFinite(healProgress, "Healing progress");
            requireFinite(starveProgress, "Starvation progress");
            requireFinite(health, "Health");
            requireFinite(maxHealth, "Maximum health");
            this.nutrition = nutrition;
            this.hunger = hunger;
            this.nutritionOnlyHunger = nutritionOnlyHunger;
            this.healProgress = healProgress;
            this.starveProgress = starveProgress;
            this.health = health;
            this.maxHealth = maxHealth;
        }
    }

    /**
     * Facts supplied by the caller after nutrient decay. hungerExempt combines creative/disableDamage and
     * the add-hunger exemptions; updateExempt is the distinct whole-update ghost/dead/tournament return.
     */
    public static final class Context {

        private final boolean inBed;
        private final boolean onHitList;
        private final boolean malnourished;
        private final boolean naturalRegeneration;
        private final int regenerationLevel;
        private final int difficulty;
        private final float globalRate;
        private final boolean hungerExempt;
        private final boolean updateExempt;

        public Context(boolean inBed, boolean onHitList, boolean malnourished, boolean naturalRegeneration,
            int regenerationLevel, int difficulty, float globalRate, boolean hungerExempt, boolean updateExempt) {
            requireFinite(globalRate, "Global hunger rate");
            if (regenerationLevel < 0) {
                throw new IllegalArgumentException("Regeneration enchantment level must be nonnegative");
            }
            this.inBed = inBed;
            this.onHitList = onHitList;
            this.malnourished = malnourished;
            this.naturalRegeneration = naturalRegeneration;
            this.regenerationLevel = regenerationLevel;
            this.difficulty = difficulty;
            this.globalRate = globalRate;
            this.hungerExempt = hungerExempt;
            this.updateExempt = updateExempt;
        }
    }

    /** Immutable phase output; callers commit progress once and send each nonzero request once. */
    public static final class RecoveryStep {

        private final float hunger;
        private final float nutritionOnlyHunger;
        private final float healProgress;
        private final float starveProgress;
        private final int healingRequest;
        private final int starvationDamageRequest;

        private RecoveryStep(float hunger, float nutritionOnlyHunger, float healProgress, float starveProgress,
            int healingRequest, int starvationDamageRequest) {
            this.hunger = hunger;
            this.nutritionOnlyHunger = nutritionOnlyHunger;
            this.healProgress = healProgress;
            this.starveProgress = starveProgress;
            this.healingRequest = healingRequest;
            this.starvationDamageRequest = starvationDamageRequest;
        }

        public float getHunger() {
            return hunger;
        }

        public float getNutritionOnlyHunger() {
            return nutritionOnlyHunger;
        }

        public float getHealProgress() {
            return healProgress;
        }

        public float getStarveProgress() {
            return starveProgress;
        }

        public int getHealingRequest() {
            return healingRequest;
        }

        public int getStarvationDamageRequest() {
            return starvationDamageRequest;
        }
    }
}
