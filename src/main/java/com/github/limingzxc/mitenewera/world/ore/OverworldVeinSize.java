package com.github.limingzxc.mitenewera.world.ore;

import java.util.Random;

/** WORLD-017. Target for one supplied Overworld start. */
public final class OverworldVeinSize {

    public enum Outcome {
        REJECTED,
        EMPTY,
        TARGET
    }

    /** The caller supplies the event outcome. WORLD-017 does not specify the full mapping of draws to hits. */
    @FunctionalInterface
    public interface Promotion {

        boolean hits(int chancesInThree);
    }

    public final OverworldOreStart start;
    public final Outcome outcome;

    /** Zero for a rejected start or a completed empty return. A positive target makes no placement guarantee. */
    public final int targetBlocks;

    private OverworldVeinSize(OverworldOreStart start, Outcome outcome, int targetBlocks) {
        this.start = start;
        this.outcome = outcome;
        this.targetBlocks = targetBlocks;
    }

    /** Sample without depth scaling. */
    public static OverworldVeinSize sample(OverworldOreStart start, boolean exists, boolean isTargetBlock,
        int baseBlocks, Random random, Promotion promotion) {
        return sample(start, exists, isTargetBlock, baseBlocks, false, 0, 0, random, promotion);
    }

    /** The caller supplies the block facts, base count and, when scaling by depth, the inclusive start bounds. */
    public static OverworldVeinSize sample(OverworldOreStart start, boolean exists, boolean isTargetBlock,
        int baseBlocks, boolean scaleByDepth, int minY, int maxY, Random random, Promotion promotion) {
        if (start == null || !exists || !isTargetBlock || baseBlocks <= 0) {
            return new OverworldVeinSize(start, Outcome.REJECTED, 0);
        }
        if (scaleByDepth && (start.y < minY || start.y > maxY)) {
            throw new IllegalArgumentException("Depth bounds must contain the start height");
        }

        float scale = 1;
        while (zeroCoin(random)) {
            float draw = random.nextFloat();
            if (!(draw >= 0 && draw < 1)) throw new IllegalArgumentException("Scale draw must be in [0,1)");
            scale = (float) (scale * (draw * .6 + .7f));
        }
        scale = Math.min(scale, 4);
        double range = (double) maxY - minY;
        if (scaleByDepth && range > 16) {
            // Provisional precision: evaluate the depth adjustment in double, then resume float sizing.
            double relativeHeight = ((double) start.y - minY) / range;
            scale = (float) (scale * (1 - relativeHeight + .5));
        }
        if (baseBlocks * scale <= 3 && zeroCoin(random)) {
            if (!zeroCoin(random)) return new OverworldVeinSize(start, Outcome.EMPTY, 0);
            scale *= 2;
        }

        int blocks = (int) (baseBlocks * scale);
        if (blocks < 1) return new OverworldVeinSize(start, Outcome.EMPTY, 0);
        if (blocks < 3) {
            if (!promotion.hits(blocks)) return new OverworldVeinSize(start, Outcome.EMPTY, 0);
            blocks = 3;
        }
        return new OverworldVeinSize(start, Outcome.TARGET, Math.min(blocks, 32));
    }

    private static boolean zeroCoin(Random random) {
        int coin = random.nextInt(2);
        if (coin < 0 || coin > 1) throw new IllegalArgumentException("Coin must be 0 or 1");
        return coin == 0;
    }
}
