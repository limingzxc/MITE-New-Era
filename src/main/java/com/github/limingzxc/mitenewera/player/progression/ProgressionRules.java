package com.github.limingzxc.mitenewera.player.progression;

/**
 * Isolated SURV-002..004 calculations. No vanilla XP fields, persistence, score or sounds are changed here.
 */
public final class ProgressionRules {

    public static final int MIN_RAW_XP = -800;
    public static final int MIN_LEVEL = -40;
    public static final int MAX_LEVEL = 200;

    private ProgressionRules() {}

    /** PC-020. Each respawn receives a fresh zero unless its previous life ended below level one. */
    public static int respawnExperience(int rawXp, boolean keepInventory) {
        if (rawXp < MIN_RAW_XP) throw new IllegalArgumentException("XP below minimum");
        return keepInventory ? rawXp : Math.min(0, Math.max(MIN_RAW_XP, rawXp - xpRequiredForLevel(1)));
    }

    /** PC-021. No negative orbs and no dependence on vanilla's projected player level. */
    public static int deathAward(int rawXp, boolean keepInventory) {
        return keepInventory ? 0 : Math.max(0, rawXp / 3);
    }

    /** Nonnegative cumulative level threshold; levels beyond the documented table use its sentinel. */
    public static int xpRequiredForLevel(int level) {
        if (level < 0) {
            throw new IllegalArgumentException("The cumulative XP table only defines nonnegative levels");
        }
        if (level > MAX_LEVEL) {
            return Integer.MAX_VALUE;
        }
        return 5 * level * level + 15 * level;
    }

    /** Reads the full int domain without mutating or normalizing the raw XP supplied by its owner. */
    public static int levelForRawXp(int rawXp, boolean creative) {
        if (rawXp < 0) {
            if (creative) {
                return 0;
            }
            long debt = -(long) rawXp;
            return (int) Math.max(-((debt + 19L) / 20L), MIN_LEVEL);
        }
        int low = 0;
        int high = MAX_LEVEL;
        while (low < high) {
            int middle = (low + high + 1) / 2;
            if (xpRequiredForLevel(middle) <= rawXp) {
                low = middle;
            } else {
                high = middle - 1;
            }
        }
        return low;
    }

    /** SURV-002. For debt we provisionally use the lower edge of each 20 XP band as its threshold. */
    public static float experienceProgress(int rawXp, boolean creative) {
        int level = levelForRawXp(rawXp, creative);
        if (rawXp < 0) {
            if (creative) return 0.0f;
            return (Math.max(rawXp, MIN_RAW_XP) - 20 * level) / 20.0f;
        }
        int start = xpRequiredForLevel(level);
        return (float) (rawXp - start) / (xpRequiredForLevel(level + 1) - start);
    }

    /** Shared health, satiation and nutrition limit; Java integer division truncates toward zero. */
    public static int capacityForLevel(int level) {
        long capacity = 6L + (level / 5) * 2L;
        return (int) Math.max(6L, Math.min(capacity, 20L));
    }

    /**
     * Returns one complete rule result for an owner to commit once. Only a level decrease clamps current
     * health/food. Finite health is required; food's upper clamp deliberately does not invent a lower clamp.
     * Positive int overflow is rejected explicitly (a project boundary decision, not a legacy guarantee).
     */
    public static ExperienceChange changeExperience(int rawXp, int delta, boolean creative, float health, int satiation,
        int nutrition) {
        if (Float.isNaN(health) || Float.isInfinite(health)) {
            throw new IllegalArgumentException("Health must be finite");
        }
        long candidate = (long) rawXp + delta;
        if (candidate > Integer.MAX_VALUE) {
            throw new ArithmeticException("Raw XP exceeds the signed int range");
        }
        int newRawXp = (int) Math.max(MIN_RAW_XP, candidate);
        int oldLevel = levelForRawXp(rawXp, creative);
        int newLevel = levelForRawXp(newRawXp, creative);
        int newCapacity = capacityForLevel(newLevel);
        if (newLevel < oldLevel) {
            health = Math.max(0.0f, Math.min(health, newCapacity));
            satiation = Math.min(satiation, newCapacity);
            nutrition = Math.min(nutrition, newCapacity);
        }
        return new ExperienceChange(rawXp, newRawXp, oldLevel, newLevel, health, satiation, nutrition);
    }

    /** Immutable output; the caller remains the only authority for committing player state. */
    public static final class ExperienceChange {

        private final int oldRawXp;
        private final int rawXp;
        private final int oldLevel;
        private final int level;
        private final float health;
        private final int satiation;
        private final int nutrition;

        private ExperienceChange(int oldRawXp, int rawXp, int oldLevel, int level, float health, int satiation,
            int nutrition) {
            this.oldRawXp = oldRawXp;
            this.rawXp = rawXp;
            this.oldLevel = oldLevel;
            this.level = level;
            this.health = health;
            this.satiation = satiation;
            this.nutrition = nutrition;
        }

        public int getOldRawXp() {
            return oldRawXp;
        }

        public int getRawXp() {
            return rawXp;
        }

        public int getOldLevel() {
            return oldLevel;
        }

        public int getLevel() {
            return level;
        }

        public int getOldCapacity() {
            return capacityForLevel(oldLevel);
        }

        public int getCapacity() {
            return capacityForLevel(level);
        }

        public float getHealth() {
            return health;
        }

        public int getSatiation() {
            return satiation;
        }

        public int getNutrition() {
            return nutrition;
        }
    }
}
