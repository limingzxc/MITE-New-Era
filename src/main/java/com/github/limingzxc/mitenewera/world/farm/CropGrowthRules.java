package com.github.limingzxc.mitenewera.world.farm;

import java.util.Objects;
import java.util.Random;

/** FARM-003/004. One ordinary crop on farmland, with coordinates relative to the crop block. */
public final class CropGrowthRules {

    private CropGrowthRules() {}

    public interface Field {

        /** Full 0..15 metadata under the 3x3 area. Only neighbors may return -1 for non-farmland. */
        int farmlandMetadata(int dx, int dz);

        /** Identity comparison with the center crop, including the four axial positions two blocks away. */
        boolean sameCrop(int dx, int dz);
    }

    private static void requireCrop(int cropMetadata) {
        if (cropMetadata < 0 || cropMetadata > 15) throw new IllegalArgumentException("Invalid crop metadata");
    }

    public static int growth(int cropMetadata) {
        requireCrop(cropMetadata);
        return cropMetadata & 7;
    }

    public static boolean mature(int cropMetadata) {
        return growth(cropMetadata) == 7;
    }

    public static boolean diseased(int cropMetadata) {
        requireCrop(cropMetadata);
        return (cropMetadata & 8) != 0;
    }

    /** Evaluate before checking drought. The result captures both the rate and the soil used to calculate it. */
    public static Evaluation evaluate(Field field, float temperature) {
        if (!Float.isFinite(temperature)) throw new IllegalArgumentException("Invalid crop temperature");
        int soil = field.farmlandMetadata(0, 0);
        if (FarmlandRules.moisture(soil) == 0) return new Evaluation(0f, soil);

        // The moist center always contributes three in addition to the starting value of one.
        float rate = 1f + 3f;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                int neighbor = field.farmlandMetadata(dx, dz);
                if (neighbor < -1 || neighbor > 15) throw new IllegalArgumentException("Invalid neighboring soil");
                if (neighbor != -1) rate += neighbor > 0 ? .75f : .25f;
            }
        }

        boolean northWest = field.sameCrop(-1, -1);
        boolean northEast = field.sameCrop(1, -1);
        boolean southWest = field.sameCrop(-1, 1);
        boolean southEast = field.sameCrop(1, 1);
        boolean diagonal = northWest || northEast || southWest || southEast;
        boolean west = field.sameCrop(-1, 0);
        boolean east = field.sameCrop(1, 0);
        boolean north = field.sameCrop(0, -1);
        boolean south = field.sameCrop(0, 1);
        if (diagonal || ((west || east) && (north || south))) rate /= 2f;
        if (FarmlandRules.fertilized(soil)) rate *= 1.5f;
        float deviation = Math.max(.8f - temperature, temperature - 1.2f);
        rate *= Math.max(1f - Math.max(deviation, 0f), 0f);
        // Ordinary crops have a humidity multiplier of one.
        rate *= .25f;

        int neighbors = (west ? 1 : 0) + (east ? 1 : 0) + (north ? 1 : 0) + (south ? 1 : 0);
        if (neighbors == 0) {
            rate *= .5f;
        } else if (neighbors == 1) {
            // Exclude the center itself. Either side of the neighbor or one more step forward qualifies.
            boolean connected;
            if (west) connected = northWest || southWest || field.sameCrop(-2, 0);
            else if (east) connected = northEast || southEast || field.sameCrop(2, 0);
            else if (north) connected = northWest || northEast || field.sameCrop(0, -2);
            else connected = southWest || southEast || field.sameCrop(0, 2);
            if (!connected) rate *= .75f;
        }
        return new Evaluation(rate, soil);
    }

    public static final class Evaluation {

        private final float rate;
        private final int soil;

        private Evaluation(float rate, int soil) {
            this.rate = rate;
            this.soil = soil;
        }

        public float rate() {
            return rate;
        }

        public int soilMetadata() {
            return soil;
        }

        /** Call only after the parent, drought and disease branches have allowed growth. */
        public Result roll(int cropMetadata, int lightAbove, Random random) {
            Objects.requireNonNull(random, "random");
            if (lightAbove < 0 || lightAbove > 15) throw new IllegalArgumentException("Invalid block light");
            if (diseased(cropMetadata) || mature(cropMetadata) || lightAbove != 15 || rate == 0f) {
                return new Result(cropMetadata, soil);
            }
            int interval = (int) (25f / rate);
            if (interval == Integer.MAX_VALUE) throw new IllegalArgumentException("Growth bound exceeds int range");
            if (random.nextInt(interval + 1) != 0) return new Result(cropMetadata, soil);
            int nextSoil = random.nextInt(256) == 0 ? FarmlandRules.moisture(soil) : soil;
            return new Result(cropMetadata + 1, nextSoil);
        }
    }

    public static final class Result {

        private final int cropMetadata;
        private final int soilMetadata;

        private Result(int cropMetadata, int soilMetadata) {
            this.cropMetadata = cropMetadata;
            this.soilMetadata = soilMetadata;
        }

        public int cropMetadata() {
            return cropMetadata;
        }

        public int soilMetadata() {
            return soilMetadata;
        }
    }
}
