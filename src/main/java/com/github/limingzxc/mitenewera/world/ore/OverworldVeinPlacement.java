package com.github.limingzxc.mitenewera.world.ore;

import java.util.Random;

import com.github.limingzxc.mitenewera.world.ore.OverworldVeinExpansion.Directions;
import com.github.limingzxc.mitenewera.world.ore.OverworldVeinExpansion.Grid;
import com.github.limingzxc.mitenewera.world.ore.OverworldVeinSize.Outcome;
import com.github.limingzxc.mitenewera.world.ore.OverworldVeinSize.Promotion;

/** WORLD-017. Size and expand one supplied Overworld start. */
public final class OverworldVeinPlacement {

    public final OverworldVeinSize size;
    public final int placedBlocks;

    private OverworldVeinPlacement(OverworldVeinSize size, int placedBlocks) {
        this.size = size;
        this.placedBlocks = placedBlocks;
    }

    /** Keep the sampled target even when the grid cannot accommodate the whole vein. */
    public static OverworldVeinPlacement place(OverworldOreStart start, boolean exists, boolean isTargetBlock,
        int baseBlocks, boolean scaleByDepth, int minY, int maxY, Random random, Promotion promotion, Grid grid,
        Directions directions) {
        OverworldVeinSize size = OverworldVeinSize
            .sample(start, exists, isTargetBlock, baseBlocks, scaleByDepth, minY, maxY, random, promotion);
        int placed = size.outcome == Outcome.TARGET
            ? OverworldVeinExpansion.grow(size.start, size.targetBlocks, grid, directions)
            : 0;
        return new OverworldVeinPlacement(size, placed);
    }
}
