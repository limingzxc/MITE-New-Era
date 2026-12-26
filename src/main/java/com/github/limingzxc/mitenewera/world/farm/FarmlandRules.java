package com.github.limingzxc.mitenewera.world.farm;

import java.util.Objects;
import java.util.Random;

import com.github.limingzxc.mitenewera.world.weather.WeatherRules;

/** FARM-001. Reads a single snapshot without modifying the world. */
public final class FarmlandRules {

    private FarmlandRules() {}

    public enum Block {
        AIR,
        WATER,
        SNOW,
        SNOW_BLOCK,
        ICE,
        CROP,
        STEM,
        OTHER
    }

    /** Offsets are relative to the farmland, including the upper plane at dy=1. */
    public interface Field {

        Block block(int dx, int dy, int dz);

        /** Host canLightningStrikeAt at (x, y+1, z). */
        boolean rainReachesAbove();
    }

    public static int moisture(int metadata) {
        if (metadata < 0 || metadata > 15) throw new IllegalArgumentException("Invalid farmland metadata");
        return metadata & 7;
    }

    public static boolean fertilized(int metadata) {
        return metadata != moisture(metadata);
    }

    public static boolean nearbyWater(Field field) {
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                boolean close = Math.abs(dx) <= 1 && Math.abs(dz) <= 1;
                for (int dy = 0; dy <= 1; dy++) {
                    Block block = Objects.requireNonNull(field.block(dx, dy, dz), "block");
                    if (block == Block.WATER) return true;
                    if (close && (block == Block.SNOW || block == Block.SNOW_BLOCK || block == Block.ICE)) return true;
                }
            }
        }
        return false;
    }

    public static float dryingChance(float temperature, float rainfall) {
        if (!Float.isFinite(temperature) || !Float.isFinite(rainfall)) {
            throw new IllegalArgumentException("Invalid climate");
        }
        return Math.max(temperature - .15f - (WeatherRules.isHighHumidity(rainfall) ? .5f : 0f), 0f);
    }

    /** One random update. Only a wet plot without either supply samples the drying roll. */
    public static Update update(int metadata, Field field, float temperature, float rainfall, Random random) {
        Objects.requireNonNull(random, "random");
        int level = moisture(metadata);
        float chance = dryingChance(temperature, rainfall);
        if (nearbyWater(field)) return new Update(metadata | 7, false);
        if (field.rainReachesAbove()) return new Update(level < 7 ? metadata + 1 : metadata, false);
        if (level > 0) return new Update(random.nextFloat() < chance ? metadata - 1 : metadata, false);
        return new Update(metadata, exposedAndUnplanted(field));
    }

    private static boolean exposedAndUnplanted(Field field) {
        if (field.block(0, 1, 0) != Block.AIR) return false;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                Block above = field.block(dx, 1, dz);
                if (above == Block.CROP || above == Block.STEM) return false;
            }
        }
        return true;
    }

    public static final class Update {

        private final int metadata;
        private final boolean eligibleForDirt;

        private Update(int metadata, boolean eligibleForDirt) {
            this.metadata = metadata;
            this.eligibleForDirt = eligibleForDirt;
        }

        public int soilMetadata() {
            return metadata;
        }

        /** Eligibility only. FARM-001 leaves the actual conversion timing unspecified. */
        public boolean eligibleForDirt() {
            return eligibleForDirt;
        }
    }
}
