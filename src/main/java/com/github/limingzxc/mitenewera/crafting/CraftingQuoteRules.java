package com.github.limingzxc.mitenewera.crafting;

import com.github.limingzxc.mitenewera.crafting.CraftingRecipe.Stack;
import com.github.limingzxc.mitenewera.crafting.OrderedCraftingRules.Match;

/** Read-only CRAFT-001..004 quotations; neither inventory, player XP nor crafting sessions are changed. */
public final class CraftingQuoteRules {

    public enum Reason {
        READY,
        NO_RECIPE,
        RECIPE_FORBIDDEN,
        UPPER_BODY_IN_WEB,
        DAMAGED_INGREDIENT,
        STATION_REQUIRED,
        STATION_MATERIAL_LOW,
        QUALITY_UNSUPPORTED,
        SKILL_MISSING,
        QUALITY_SKILL_POLICY_REQUIRED,
        EXPERIENCE_LOW
    }

    private CraftingQuoteRules() {}

    /**
     * Bonuses and effective quality range are resolved player/world facts, not client suggestions. The
     * grade-range formula and quality fallback for missing skills belong to the future player adapter.
     * This kernel refuses that unresolved skill branch rather than inventing a minimum grade.
     */
    public static final class Context {

        private final int rawXp;
        private final int minimumQuality;
        private final int maximumQuality;
        private final boolean hasFoodEnergy;
        private final boolean upperBodyInWeb;
        private final boolean benchPresent;
        private final float benchDurability;
        private final float levelBonus;
        private final float benchBonus;
        private final boolean clumsiness;
        private final boolean skillsEnabled;
        private final int skillset;

        public Context(int rawXp, int minimumQuality, int maximumQuality, boolean hasFoodEnergy, boolean upperBodyInWeb,
            boolean benchPresent, float benchDurability, float levelBonus, float benchBonus, boolean clumsiness,
            boolean skillsEnabled, int skillset) {
            CraftingRecipe.quality(minimumQuality);
            CraftingRecipe.quality(maximumQuality);
            if (minimumQuality > maximumQuality || skillset < 0)
                throw new IllegalArgumentException("Invalid capability");
            CraftingRecipe.nonnegative(benchDurability, "bench durability");
            if (!Float.isFinite(levelBonus) || levelBonus <= -1f)
                throw new IllegalArgumentException("Invalid level bonus");
            CraftingRecipe.nonnegative(benchBonus, "bench bonus");
            if (!benchPresent && (benchDurability != 0f || benchBonus != 0f)) {
                throw new IllegalArgumentException("Absent bench cannot supply durability or a bonus");
            }
            if (benchPresent && benchDurability == 0f) throw new IllegalArgumentException("Bench needs durability");
            if (!Float.isFinite(1f + levelBonus + benchBonus)) throw new IllegalArgumentException("Bonus overflow");
            this.rawXp = rawXp;
            this.minimumQuality = minimumQuality;
            this.maximumQuality = maximumQuality;
            this.hasFoodEnergy = hasFoodEnergy;
            this.upperBodyInWeb = upperBodyInWeb;
            this.benchPresent = benchPresent;
            this.benchDurability = benchDurability;
            this.levelBonus = levelBonus;
            this.benchBonus = benchBonus;
            this.clumsiness = clumsiness;
            this.skillsEnabled = skillsEnabled;
            this.skillset = skillset;
        }
    }

    public static Quote quote(Match match, Context context, Integer selectedQuality) {
        if (context == null) throw new IllegalArgumentException("Context is required");
        if (selectedQuality != null) CraftingRecipe.quality(selectedQuality);
        if (match == null) return new Quote(null, Reason.NO_RECIPE, null);
        CraftingRecipe recipe = match.getRecipe();
        if (recipe.isForbidden()) return rejected(match, Reason.RECIPE_FORBIDDEN);
        if (context.upperBodyInWeb) return rejected(match, Reason.UPPER_BODY_IN_WEB);
        for (Stack stack : match.getGrid()
            .getCells()) {
            if (stack != null && stack.getDamage() > 0) return rejected(match, Reason.DAMAGED_INGREDIENT);
        }
        Float bench = recipe.getRequiredBenchDurability();
        if (bench != null && !context.benchPresent) return rejected(match, Reason.STATION_REQUIRED);
        if (bench != null && context.benchDurability < bench) return rejected(match, Reason.STATION_MATERIAL_LOW);
        Integer maximum = recipe.getMaximumQuality();
        if ((maximum == null) != (selectedQuality == null)
            || selectedQuality != null && (selectedQuality > maximum || selectedQuality < context.minimumQuality
                || selectedQuality > context.maximumQuality))
            return rejected(match, Reason.QUALITY_UNSUPPORTED);
        int[] skills = recipe.getStoredSkillsets();
        if (context.skillsEnabled && skills != null && !hasSkillset(skills, context.skillset)) {
            return rejected(match, maximum == null ? Reason.SKILL_MISSING : Reason.QUALITY_SKILL_POLICY_REQUIRED);
        }
        Terms terms = calculateTerms(
            recipe.getUnmodifiedDifficulty(),
            selectedQuality,
            recipe.isXpExempt(),
            context.clumsiness,
            context.levelBonus,
            context.benchBonus);
        if (terms.xpCost > 0 && context.rawXp < terms.xpCost) return rejected(match, Reason.EXPERIENCE_LOW);
        return new Quote(match, Reason.READY, terms, context.hasFoodEnergy);
    }

    /** CRAFT-002 advances elapsed ticks only while both explicit proceed and energy are true. */
    public static boolean mayAdvance(boolean craftingProceed, boolean hasFoodEnergy) {
        return craftingProceed && hasFoodEnergy;
    }

    private static boolean hasSkillset(int[] alternatives, int skills) {
        for (int required : alternatives) if ((skills & required) == required) return true;
        return false;
    }

    private static Quote rejected(Match match, Reason reason) {
        return new Quote(match, reason, null);
    }

    /**
     * Formula fixture entry. Uses float32 subtraction/division and the float32 exponent widened to
     * double by Math.pow (DIFF-E-916). Unrepresentable terms are rejected: extreme overflow emulation
     * is outside this explicitly bounded kernel, not a claim of legacy overflow equivalence.
     */
    public static Terms calculateTerms(float unmodifiedDifficulty, Integer quality, boolean xpExempt,
        boolean clumsiness, float levelBonus, float benchBonus) {
        CraftingRecipe.nonnegative(unmodifiedDifficulty, "difficulty");
        if (quality != null) CraftingRecipe.quality(quality);
        if (!Float.isFinite(levelBonus) || levelBonus <= -1f) throw new IllegalArgumentException("Invalid level bonus");
        CraftingRecipe.nonnegative(benchBonus, "bench bonus");
        float denominator = 1f + levelBonus + benchBonus;
        if (!Float.isFinite(denominator)) throw new IllegalArgumentException("Bonus overflow");
        float difficulty = unmodifiedDifficulty;
        if (quality != null) for (int grade = 2; grade < quality; grade++) difficulty *= 2f;
        if (!Float.isFinite(difficulty)) throw new ArithmeticException("Difficulty overflow");
        long baseTicks = difficulty < 25f ? 25L
            : difficulty <= 100f ? Math.round(difficulty) : Math.round(Math.pow(difficulty - 100f, .8f)) + 100L;
        if (baseTicks < 0 || baseTicks > Integer.MAX_VALUE / (clumsiness ? 2L : 1L)) {
            throw new ArithmeticException("Base period exceeds supported integer range");
        }
        int base = (int) baseTicks * (clumsiness ? 2 : 1);
        float period = Math.max(base / denominator, 25f);
        if (period >= 2147483648f) throw new ArithmeticException("Period exceeds supported integer range");
        int xp = 0;
        if (quality != null && quality > 2 && !xpExempt) {
            float cost = difficulty / 5f;
            if (cost >= 2147483648f) throw new ArithmeticException("XP exceeds supported integer range");
            xp = Math.round(cost);
            if (clumsiness) xp = Math.multiplyExact(xp, 2);
        }
        return new Terms(difficulty, base, (int) period, xp);
    }

    public static final class Terms {

        private final float difficulty;
        private final int baseTicks;
        private final int periodTicks;
        private final int xpCost;

        private Terms(float difficulty, int baseTicks, int periodTicks, int xpCost) {
            this.difficulty = difficulty;
            this.baseTicks = baseTicks;
            this.periodTicks = periodTicks;
            this.xpCost = xpCost;
        }

        public float getDifficulty() {
            return difficulty;
        }

        public int getBaseTicks() {
            return baseTicks;
        }

        public int getPeriodTicks() {
            return periodTicks;
        }

        public int getXpCost() {
            return xpCost;
        }
    }

    public static final class Quote {

        private final Match match;
        private final Reason reason;
        private final Terms terms;
        private final boolean canAdvance;

        private Quote(Match match, Reason reason, Terms terms) {
            this(match, reason, terms, false);
        }

        private Quote(Match match, Reason reason, Terms terms, boolean canAdvance) {
            this.match = match;
            this.reason = reason;
            this.terms = terms;
            this.canAdvance = canAdvance;
        }

        public Match getMatch() {
            return match;
        }

        public Reason getReason() {
            return reason;
        }

        public boolean canStart() {
            return reason == Reason.READY;
        }

        /** Whether the observed player currently meets the runtime tick gate, not a promise for later ticks. */
        public boolean canAdvance() {
            return canStart() && canAdvance;
        }

        /** Rejected quotations expose no executable terms. Even ready quotes do not authorize a commit. */
        public Terms getTerms() {
            return terms;
        }
    }
}
