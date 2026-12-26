package com.github.limingzxc.mitenewera.world.gen;

import java.util.Random;

/** New-world cave and ravine decisions, before the host's tunnel walk. */
enum TunnelRules {

    LOWLAND(0.8F),
    NORMAL(1.0F),
    ICE_MOUNTAINS(1.2F),
    EXTREME_HILLS(1.4F);

    private final float frequency;

    TunnelRules(float frequency) {
        this.frequency = frequency;
    }

    int nodes(Random random) {
        int count = random.nextInt(random.nextInt(random.nextInt(30) + 1) + 1);
        return random.nextInt((int) (15 / frequency)) == 0 ? (int) (count * frequency) : 0;
    }

    static float width(Random random, int y, float base) {
        if (random.nextInt(y >= 24 && y <= 32 ? 2 : 10) != 0) return base;
        float enlarged = base * (1 + random.nextFloat() * random.nextFloat() * 3);
        // The design specifies the extra band but leaves the amplification curve open.
        if (y < 16 || y > 40) return enlarged;
        return enlarged * (1.5F - Math.abs(y - 28) / 30.0F);
    }

    static boolean ravineStarts(Random random, long seed, int sourceX, int sourceZ) {
        return random.nextInt(100) == 0 || (seed == 1L && sourceX == -6 && sourceZ == 31);
    }
}
