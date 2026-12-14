package com.github.limingzxc.mitenewera.world.ore;

import java.util.Optional;

import com.github.limingzxc.mitenewera.world.ore.OreAttemptRules.Resource;

/** WORLD-014 inputs to WORLD-017, before any Underworld vein sizing or placement. */
public final class UnderworldVeinParameters {

    private final int baseBlocks;
    private final boolean scaleByDepth;

    private UnderworldVeinParameters(int baseBlocks, boolean scaleByDepth) {
        this.baseBlocks = baseBlocks;
        this.scaleByDepth = scaleByDepth;
    }

    /** The budget determines eligibility only. Its multipliers do not change the base block count. */
    public static Optional<UnderworldVeinParameters> lookup(Resource resource, int offset) {
        if (!resource.underworldBudget(offset)
            .isPresent()) {
            return Optional.empty();
        }
        return Optional.of(parametersFor(resource));
    }

    private static UnderworldVeinParameters parametersFor(Resource resource) {
        switch (resource) {
            case GRAVEL:
                return new UnderworldVeinParameters(32, false);
            case COPPER:
            case SILVER:
            case IRON:
                return new UnderworldVeinParameters(6, true);
            case GOLD:
                return new UnderworldVeinParameters(4, true);
            case MITHRIL:
            case ADAMANTIUM:
                return new UnderworldVeinParameters(3, true);
            case INFESTED_STONE:
            case DIAMOND:
            case LAPIS_LAZULI:
                return new UnderworldVeinParameters(3, false);
            case REDSTONE:
                return new UnderworldVeinParameters(5, false);
            default:
                throw new IllegalStateException("Missing Underworld vein parameters for " + resource);
        }
    }

    public int getBaseBlocks() {
        return baseBlocks;
    }

    public boolean isDepthScalingEnabled() {
        return scaleByDepth;
    }
}
