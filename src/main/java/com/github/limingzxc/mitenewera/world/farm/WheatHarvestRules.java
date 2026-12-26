package com.github.limingzxc.mitenewera.world.farm;

import java.util.Objects;

/** FARM-007. Produces an unrounded wheat drop request for the drop system. */
public final class WheatHarvestRules {

    private WheatHarvestRules() {}

    public enum Cause {
        PLAYER_HARVEST,
        DROUGHT,
        SNOW,
        SELF_DROP,
        OTHER
    }

    public enum Drop {
        NONE,
        SEED,
        WHEAT
    }

    public static final class HarvestContext {

        public final int cropMetadata;
        public final Cause cause;
        public final boolean effectiveTool;
        public final float harvestingLevelFraction;

        /** Tool eligibility and the fraction are provided by the caller, not inferred from an item type. */
        public HarvestContext(int metadata, Cause cause, boolean effectiveTool, float fraction) {
            CropGrowthRules.growth(metadata);
            if (!Float.isFinite(fraction) || fraction < 0f || fraction > 1f) {
                throw new IllegalArgumentException("Invalid harvesting level fraction");
            }
            this.cropMetadata = metadata;
            this.cause = Objects.requireNonNull(cause, "cause");
            this.effectiveTool = effectiveTool;
            this.harvestingLevelFraction = fraction;
        }
    }

    public static final class Plan {

        public final Drop drop;
        public final int baseCount;
        public final float multiplier;

        private Plan(Drop drop, float multiplier) {
            this.drop = drop;
            this.baseCount = drop == Drop.NONE ? 0 : 1;
            this.multiplier = multiplier;
        }
    }

    public static Plan evaluate(HarvestContext context) {
        int metadata = context.cropMetadata;
        if (context.cause == Cause.OTHER || CropGrowthRules.diseased(metadata)) return new Plan(Drop.NONE, 1f);
        if (CropGrowthRules.growth(metadata) == 0) return new Plan(Drop.SEED, 1f);
        if (!CropGrowthRules.mature(metadata) || context.cause == Cause.SELF_DROP) return new Plan(Drop.NONE, 1f);
        float bonus = context.effectiveTool ? .5f * context.harvestingLevelFraction : 0f;
        return new Plan(Drop.WHEAT, 1f + bonus);
    }
}
