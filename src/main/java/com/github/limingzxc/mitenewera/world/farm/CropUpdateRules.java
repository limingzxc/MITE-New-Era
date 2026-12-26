package com.github.limingzxc.mitenewera.world.farm;

import java.util.Objects;
import java.util.Random;

import com.github.limingzxc.mitenewera.world.weather.WeatherRules;

/** FARM-005/006. Plans one ordinary crop update without changing the field or issuing drops. */
public final class CropUpdateRules {

    private CropUpdateRules() {}

    public interface Environment extends CropGrowthRules.Field {

        float temperature();

        float rainfall();

        int blockLightAbove();

        boolean nearbyWater();

        boolean dedicatedServer();

        boolean bloodMoonNight();

        boolean standardOpaqueAbove();

        boolean outdoors();

        /** Any live crop's metadata, or -1 if the sampled block is absent or is not a live crop. */
        int liveCropMetadata(int dx, int dy, int dz);
    }

    public enum Action {
        PARENT_HANDLED,
        UNCHANGED,
        DROUGHT_DEATH,
        DROUGHT_HARVEST_AND_REMOVE,
        DISEASE_DEATH,
        INFECT_CENTER,
        INFECT_NEIGHBOR,
        GROW
    }

    /** Only the selected action may be committed. A neighbor infection targets the given offset exclusively. */
    public static final class Result {

        public final Action action;
        /** Crop metadata at the target, dead growth for death, or the original harvest input for removal. */
        public final int cropMetadata;
        /** Center farmland after the update. Both metadata fields are absent (-1) when the parent handled it. */
        public final int soilMetadata;
        public final int dx;
        public final int dy;
        public final int dz;

        private Result(Action action, int cropMetadata, int soilMetadata) {
            this(action, cropMetadata, soilMetadata, 0, 0, 0);
        }

        private Result(Action action, int cropMetadata, int soilMetadata, int dx, int dy, int dz) {
            this.action = action;
            this.cropMetadata = cropMetadata;
            this.soilMetadata = soilMetadata;
            this.dx = dx;
            this.dy = dy;
            this.dz = dz;
        }
    }

    public static float diseaseProbability(float temperature, float rainfall, int lightAbove) {
        if (!Float.isFinite(temperature) || !Float.isFinite(rainfall)) {
            throw new IllegalArgumentException("Invalid biome climate");
        }
        if (lightAbove < 0 || lightAbove > 15) throw new IllegalArgumentException("Invalid block light");
        float delta = Math.max(0f, Math.max(1f - temperature, temperature - 1.2f));
        float humidity = WeatherRules.isHighHumidity(rainfall) ? 1.5f : 1f;
        return .0005f * Math.max((1f - delta) * humidity, 0f) * (1f - lightAbove / 16f);
    }

    public static Result update(boolean parentHandled, int cropMetadata, Environment field, Random random) {
        if (parentHandled) return new Result(Action.PARENT_HANDLED, -1, -1);
        Objects.requireNonNull(random, "random");
        int growth = CropGrowthRules.growth(cropMetadata);
        float temperature = field.temperature();
        CropGrowthRules.Evaluation evaluation = CropGrowthRules.evaluate(field, temperature);
        int soil = evaluation.soilMetadata();
        if (evaluation.rate() == 0f && !field.nearbyWater()) {
            if (random.nextFloat() >= .05f) return new Result(Action.UNCHANGED, cropMetadata, soil);
            if (CropGrowthRules.mature(cropMetadata)) {
                return new Result(Action.DROUGHT_HARVEST_AND_REMOVE, cropMetadata, soil);
            }
            return new Result(Action.DROUGHT_DEATH, growth, soil);
        }

        if (CropGrowthRules.diseased(cropMetadata)) {
            return updateDiseased(cropMetadata, growth, soil, field, random);
        }

        int light = field.blockLightAbove();
        float probability = diseaseProbability(temperature, field.rainfall(), light);
        // Project ordering: gate the extra draw on exposure, then always roll ordinary disease.
        boolean moonInfection = !field.dedicatedServer() && field.bloodMoonNight()
            && (!field.standardOpaqueAbove() || field.outdoors())
            && random.nextFloat() < .25f;
        boolean ordinaryInfection = random.nextFloat() < probability;
        if (moonInfection || ordinaryInfection) return new Result(Action.INFECT_CENTER, cropMetadata | 8, soil);

        CropGrowthRules.Result result = evaluation.roll(cropMetadata, light, random);
        Action action = result.cropMetadata() == cropMetadata ? Action.UNCHANGED : Action.GROW;
        return new Result(action, result.cropMetadata(), result.soilMetadata());
    }

    private static Result updateDiseased(int crop, int growth, int soil, Environment field, Random random) {
        if (random.nextInt(64) == 0) return new Result(Action.DISEASE_DEATH, Math.min(growth, 6), soil);
        if (random.nextInt(2) == 0) return new Result(Action.UNCHANGED, crop, soil);

        // One X/Y/Z draw sequence, even when it selects the original plant or an unavailable target.
        int dx = random.nextInt(3) - 1;
        int dy = random.nextInt(3) - 1;
        int dz = random.nextInt(3) - 1;
        if (dx != 0 || dy != 0 || dz != 0) {
            int target = field.liveCropMetadata(dx, dy, dz);
            if (target != -1 && !CropGrowthRules.diseased(target)) {
                return new Result(Action.INFECT_NEIGHBOR, target | 8, soil, dx, dy, dz);
            }
        }
        return new Result(Action.UNCHANGED, crop, soil);
    }
}
