package com.github.limingzxc.mitenewera.fishing;

/** ADV-021 for a single attempt after the caller has passed the ADV-020 environment checks. */
public final class FishingBiteRules {

    private FishingBiteRules() {}

    @FunctionalInterface
    public interface RandomSource {

        int nextInt(int bound);
    }

    /** The caller resolves the adjusted clock, effective blue moon and canLightningStrikeAt above the water. */
    public static final class Facts {

        private final int adjustedTimeOfDay;
        private final boolean blueMoon;
        private final boolean canLightningStrikeAboveWater;
        private final boolean skillsEnabled;
        private final boolean hasFishingSkill;
        private final int fishingFortune;
        private final boolean rawWormInHotbar;

        public Facts(int adjustedTimeOfDay, boolean blueMoon, boolean canLightningStrikeAboveWater,
            boolean skillsEnabled, boolean hasFishingSkill, int fishingFortune, boolean rawWormInHotbar) {
            if (adjustedTimeOfDay < 0 || adjustedTimeOfDay >= 24000) {
                throw new IllegalArgumentException("Adjusted time of day must be in [0,24000)");
            }
            if (fishingFortune < 0) {
                throw new IllegalArgumentException("Fishing Fortune must be nonnegative");
            }
            this.adjustedTimeOfDay = adjustedTimeOfDay;
            this.blueMoon = blueMoon;
            this.canLightningStrikeAboveWater = canLightningStrikeAboveWater;
            this.skillsEnabled = skillsEnabled;
            this.hasFishingSkill = hasFishingSkill;
            this.fishingFortune = fishingFortune;
            this.rawWormInHotbar = rawWormInHotbar;
        }
    }

    /** Reject a zero bound from unsupported inputs instead of inventing a maximum Fortune level. */
    public static int denominator(Facts facts) {
        if (facts == null) throw new IllegalArgumentException("Fishing facts are required");
        int time = facts.adjustedTimeOfDay;
        int distance = Math.min(Math.abs(time - 5500), Math.abs(time - 17500));
        // Keep both float operations before truncation (e.g. distance 633 gives 632).
        float timeFactor = distance / 600.0f;
        int bound = facts.blueMoon ? 600 : Math.max(600, Math.min((int) (600.0f * timeFactor), 2400));
        if (facts.canLightningStrikeAboveWater) bound /= 2;
        if (facts.skillsEnabled && !facts.hasFishingSkill) bound *= 2;
        for (int level = 0; level < facts.fishingFortune && bound > 0; level++) {
            bound = bound * 9 / 10;
        }
        if (facts.rawWormInHotbar) bound = (int) (bound * 0.5);
        if (bound == 0) throw new IllegalArgumentException("Fishing modifiers give a zero denominator");
        return bound;
    }

    /** Draw exactly once from [0, denominator), including when the only possible value is zero. */
    public static boolean bites(Facts facts, RandomSource random) {
        if (random == null) throw new IllegalArgumentException("A random source is required");
        int bound = denominator(facts);
        int draw = random.nextInt(bound);
        if (draw < 0 || draw >= bound) {
            throw new IllegalArgumentException("Random draw must be in [0," + bound + ")");
        }
        return draw == 0;
    }
}
