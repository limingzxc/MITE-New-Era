package com.github.limingzxc.mitenewera.world.spawn;

import java.util.Random;

/** WORLD-006. The caller counts hostile entities per layer and owns the temporary counters. */
public final class SpawnBudgetRules {

    private SpawnBudgetRules() {}

    public enum Layer {

        DEEP(.1f, 2),
        SHALLOW(.17f, 1);

        private final float baseChance;
        private final int capacityFactor;

        Layer(float baseChance, int capacityFactor) {
            this.baseChance = baseChance;
            this.capacityFactor = capacityFactor;
        }

        public int capacity(int eligibleChunks) {
            if (eligibleChunks < 0) throw new IllegalArgumentException("Negative eligible chunk count");
            int base = (int) (50L * eligibleChunks / 256);
            return base * capacityFactor;
        }

        public boolean hasRoom(int eligibleChunks, int existing) {
            if (existing < 0) throw new IllegalArgumentException("Negative hostile count");
            return existing < capacity(eligibleChunks);
        }

        public float chance(float multiplier) {
            if (!(multiplier >= 0f && multiplier <= 2f)) throw new IllegalArgumentException("Invalid spawn multiplier");
            return baseChance * multiplier;
        }
    }

    public static Layer layerAt(double y) {
        if (!Double.isFinite(y)) throw new IllegalArgumentException("Invalid hostile height");
        return y < 60 ? Layer.DEEP : Layer.SHALLOW;
    }

    public static float multiplier(boolean overworld, boolean halved, boolean doubled, boolean disabled,
        boolean bloodMoonDay, boolean thundering) {
        if (!overworld) return .25f;
        float value = 1f;
        if (halved) value *= .5f;
        if (doubled) value *= 2f;
        if (disabled) value = 0f;
        if ((bloodMoonDay || thundering) && value < 1f) value = 1f;
        return value;
    }

    /** Project sampling convention: one independent float per layer, deep first, before capacity checks. */
    public static Attempts roll(float multiplier, Random random) {
        float deepChance = Layer.DEEP.chance(multiplier);
        float shallowChance = Layer.SHALLOW.chance(multiplier);
        return new Attempts(random.nextFloat() < deepChance, random.nextFloat() < shallowChance);
    }

    public static final class Attempts {

        public final boolean deep;
        public final boolean shallow;

        private Attempts(boolean deep, boolean shallow) {
            this.deep = deep;
            this.shallow = shallow;
        }
    }
}
