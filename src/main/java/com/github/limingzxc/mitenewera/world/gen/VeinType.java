package com.github.limingzxc.mitenewera.world.gen;

import java.util.Random;

/** Overworld budgets and origin heights in generation order (WORLD-014, WORLD-015). */
public enum VeinType {

    DIRT(200, 32, 32, 128, false),
    GRAVEL(200, 32, 24, 128, false),
    COAL(50, 16, 16, 96, false),
    COPPER(40, 6, 0, 128, true),
    SILVER(10, 6, 0, 96, true),
    GOLD(20, 4, 0, 48, true),
    IRON(60, 6, 0, 64, true),
    MITHRIL(10, 3, 0, 32, true),
    SILVERFISH(5, 3, 0, 24, true),
    REDSTONE(10, 5, 0, 24, false),
    DIAMOND(5, 3, 0, 32, false),
    LAPIS(5, 3, 8, 40, false);

    final int attempts;
    final int baseSize;
    final int minY;
    final int maxY;
    final boolean depthBonus;

    VeinType(int attempts, int baseSize, int minY, int maxY, boolean depthBonus) {
        this.attempts = attempts;
        this.baseSize = baseSize;
        this.minY = minY;
        this.maxY = maxY;
        this.depthBonus = depthBonus;
    }

    int originY(Random random) {
        return minY + (int) (relativeHeight(random) * (maxY - minY + 1));
    }

    private double relativeHeight(Random random) {
        if (this == LAPIS) return (random.nextFloat() + random.nextFloat()) / 2.0;
        if (this == COPPER && random.nextInt(2) == 0) return random.nextFloat() * 0.6 + 0.4;
        boolean high = this == DIRT || this == GRAVEL || this == COAL;
        while (true) {
            float candidate = random.nextFloat();
            float threshold = random.nextFloat();
            if (high ? candidate > threshold : candidate < threshold) return candidate;
        }
    }

    /** WORLD-017. Zero includes the branches which complete without placing anything. */
    int targetSize(Random random, int y) {
        float scale = 1;
        while (random.nextInt(2) == 0) {
            scale *= random.nextFloat() * 0.6 + 0.7F;
        }
        scale = Math.min(scale, 4);
        int range = maxY - minY;
        if (depthBonus && range > 16) scale *= 1.5F - (float) (y - minY) / range;
        if (baseSize * scale <= 3 && random.nextInt(2) == 0) {
            if (random.nextInt(2) != 0) return 0;
            scale *= 2;
        }
        int size = (int) (baseSize * scale);
        if (size < 1) return 0;
        if (size < 3) return random.nextInt(3) < size ? 3 : 0;
        return Math.min(size, 32);
    }
}
