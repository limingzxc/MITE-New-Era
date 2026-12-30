package com.github.limingzxc.mitenewera.world.ore;

import java.util.Optional;
import java.util.Random;
import java.util.function.DoubleSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

import com.github.limingzxc.mitenewera.world.ore.OreAttemptRules.Resource;
import com.github.limingzxc.mitenewera.world.ore.OverworldOreStart.Column;
import com.github.limingzxc.mitenewera.world.ore.OverworldVeinExpansion.Directions;
import com.github.limingzxc.mitenewera.world.ore.OverworldVeinExpansion.Grid;
import com.github.limingzxc.mitenewera.world.ore.OverworldVeinSize.Promotion;

/** WORLD-014/015/017. One Overworld attempt for the supplied resource. */
public final class OverworldOreAttemptPlacement {

    private final int baseBlocks;
    private final boolean scaleByDepth;
    private final int maxY;

    private OverworldOreAttemptPlacement(int baseBlocks, boolean scaleByDepth, int maxY) {
        this.baseBlocks = baseBlocks;
        this.scaleByDepth = scaleByDepth;
        this.maxY = maxY;
    }

    /** Only a missing start returns an empty Optional. Keep rejected and empty placements for every hit. */
    public static Optional<OverworldVeinPlacement> attempt(Resource resource, Random gateRandom,
        Supplier<Column> pickColumn, DoubleSupplier heightRandom, Predicate<OverworldOreStart> exists,
        Predicate<OverworldOreStart> isTargetBlock, Random sizeRandom, Promotion promotion, Grid grid,
        Directions directions) {
        return OverworldOreStart.attempt(resource, gateRandom, pickColumn, heightRandom)
            .map(start -> {
                boolean present = exists.test(start);
                boolean replaceable = present && isTargetBlock.test(start);
                OverworldOreAttemptPlacement params = parametersFor(resource);
                return OverworldVeinPlacement.place(
                    start,
                    present,
                    replaceable,
                    params.baseBlocks,
                    params.scaleByDepth,
                    0,
                    params.maxY,
                    sizeRandom,
                    promotion,
                    grid,
                    directions);
            });
    }

    // All depth-scaled resources start at Y=0. With scaling off, placement ignores both bounds.
    private static OverworldOreAttemptPlacement parametersFor(Resource resource) {
        switch (resource) {
            case DIRT:
            case GRAVEL:
                return new OverworldOreAttemptPlacement(32, false, 0);
            case COAL:
                return new OverworldOreAttemptPlacement(16, false, 0);
            case COPPER:
                return new OverworldOreAttemptPlacement(6, true, 128);
            case SILVER:
                return new OverworldOreAttemptPlacement(6, true, 96);
            case GOLD:
                return new OverworldOreAttemptPlacement(4, true, 48);
            case IRON:
                return new OverworldOreAttemptPlacement(6, true, 64);
            case MITHRIL:
                return new OverworldOreAttemptPlacement(3, true, 32);
            case INFESTED_STONE:
                return new OverworldOreAttemptPlacement(3, true, 24);
            case REDSTONE:
                return new OverworldOreAttemptPlacement(5, false, 0);
            case DIAMOND:
            case LAPIS_LAZULI:
                return new OverworldOreAttemptPlacement(3, false, 0);
            default:
                throw new IllegalArgumentException("No Overworld placement parameters for " + resource);
        }
    }
}
