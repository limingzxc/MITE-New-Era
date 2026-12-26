package com.github.limingzxc.mitenewera.world.farm;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.Random;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.farm.CropUpdateRules.Action;
import com.github.limingzxc.mitenewera.world.farm.CropUpdateRules.Result;

public class CropUpdateRulesTest {

    @Test
    public void handledParentNeverReadsTheOldCropOrField() {
        Result result = CropUpdateRules.update(true, -1, null, new Script());
        assertEquals(Action.PARENT_HANDLED, result.action);
        assertEquals(-1, result.cropMetadata);
        assertEquals(-1, result.soilMetadata);
    }

    @Test
    public void wa07DensePlotRollsDiseaseBeforeGrowthAndOnlyThenUsesFertilizer() {
        Plot plot = new Plot();
        plot.dense = true;
        plot.check(6, Action.UNCHANGED, 6, .9f, 21, 20);
        assertEquals(7, plot.check(6, Action.GROW, 7, .9f, 21, 0, 256, 0).soilMetadata);
        plot.soil = 15;
        plot.check(6, Action.INFECT_CENTER, 14, 0f);
        plot.check(6, Action.UNCHANGED, 6, .9f, 14, 13);
        assertEquals(15, plot.check(6, Action.GROW, 7, .9f, 14, 0, 256, 255).soilMetadata);
        assertEquals(7, plot.check(6, Action.GROW, 7, .9f, 14, 0, 256, 0).soilMetadata);
    }

    @Test
    public void wa08WetSoilAtExtremeTemperatureEndsWithOneDroughtDrawEvenOnMiss() {
        Plot plot = new Plot();
        plot.temperature = 2.2f;
        plot.light = -1;
        plot.check(3, Action.DROUGHT_DEATH, 3, .049f);
        plot.check(3, Action.UNCHANGED, 3, .05f);
        plot.check(7, Action.DROUGHT_HARVEST_AND_REMOVE, 7, .049f);
    }

    @Test
    public void droughtPrecedesDiseaseAndPreservesTheOriginalMatureHarvestInput() {
        Plot plot = new Plot();
        plot.soil = 8;
        plot.check(14, Action.DROUGHT_DEATH, 6, 0f);
        plot.check(15, Action.DROUGHT_HARVEST_AND_REMOVE, 15, 0f);
        plot.check(15, Action.UNCHANGED, 15, .05f);
    }

    @Test
    public void nearbyWaterSuppressesOnlyDroughtAndCannotRestoreGrowthAtZeroRate() {
        Plot plot = new Plot();
        plot.soil = 0;
        plot.water = true;
        plot.check(2, Action.INFECT_CENTER, 10, 0f);
        plot.check(2, Action.UNCHANGED, 2, .049f);
        plot.check(10, Action.DISEASE_DEATH, 2, 64, 0);
    }

    @Test
    public void wa09DiseaseDeathCapsGrowthAtSixAndSurvivalMayStopWithoutSampling() {
        Plot plot = new Plot();
        plot.check(15, Action.DISEASE_DEATH, 6, 64, 0);
        plot.check(11, Action.DISEASE_DEATH, 3, 64, 0);
        plot.check(11, Action.UNCHANGED, 11, 64, 63, 2, 0);
        assertEquals(0, plot.targetReads);
    }

    @Test
    public void oneThreeDimensionalSampleCanInfectAnotherSpeciesWithoutChangingTheSource() {
        Plot plot = new Plot();
        plot.target = 7;
        Result result = plot.check(9, Action.INFECT_NEIGHBOR, 15, 64, 1, 2, 1, 3, 0, 3, 2, 3, 1);
        assertEquals(-1, result.dx);
        assertEquals(1, result.dy);
        assertEquals(0, result.dz);
        assertEquals(1, plot.targetReads);
        assertEquals(7, plot.target);
    }

    @Test
    public void centerAbsentAndAlreadyInfectedSamplesNeverRetry() {
        Plot plot = new Plot();
        plot.check(8, Action.UNCHANGED, 8, 64, 1, 2, 1, 3, 1, 3, 1, 3, 1);
        assertEquals(0, plot.targetReads);
        plot.check(8, Action.UNCHANGED, 8, 64, 1, 2, 1, 3, 0, 3, 2, 3, 1);
        assertEquals(1, plot.targetReads);
        plot.target = 14;
        plot.check(8, Action.UNCHANGED, 8, 64, 1, 2, 1, 3, 0, 3, 2, 3, 1);
        assertEquals(2, plot.targetReads);
    }

    @Test
    public void wa10BloodMoonExtraDrawIsLocalOnlyAndOrdinaryDiseaseStillRuns() {
        Plot plot = new Plot();
        plot.bloodMoon = true;
        plot.dedicated = true;
        plot.check(4, Action.UNCHANGED, 4, .24f, 51, 50);
        plot.check(4, Action.INFECT_CENTER, 12, 0f);
        plot.dedicated = false;
        plot.check(4, Action.INFECT_CENTER, 12, .24f, .9f);
        plot.check(4, Action.UNCHANGED, 4, .25f, .9f, 51, 50);
        plot.check(4, Action.INFECT_CENTER, 12, .25f, 0f);
    }

    @Test
    public void outdoorsCanOverrideAnOpaqueCeilingButShelteredCropsSkipTheExtraDraw() {
        Plot plot = new Plot();
        plot.bloodMoon = true;
        plot.opaque = true;
        plot.check(7, Action.UNCHANGED, 7, .1f);
        plot.outdoors = true;
        plot.check(7, Action.INFECT_CENTER, 15, .1f, .9f);
        plot.bloodMoon = false;
        plot.check(7, Action.UNCHANGED, 7, .1f);
    }

    @Test
    public void diseaseUsesItsOwnTemperaturePlateauStrictHumidityAndLightAbove() {
        assertEquals(.00003125f, CropUpdateRules.diseaseProbability(1f, .85f, 15), 0f);
        assertEquals(.000046875f, CropUpdateRules.diseaseProbability(1.2f, .8501f, 15), 1e-10f);
        assertEquals(.0004f, CropUpdateRules.diseaseProbability(.8f, .5f, 0), 1e-10f);
        assertEquals(.00025f, CropUpdateRules.diseaseProbability(1.7f, 0f, 0), 1e-10f);
        assertEquals(0f, CropUpdateRules.diseaseProbability(-.1f, 1f, 0), 0f);
        assertEquals(0f, CropUpdateRules.diseaseProbability(2.2f, 1f, 0), 0f);
        Plot plot = new Plot();
        plot.light = 14;
        plot.check(2, Action.INFECT_CENTER, 10, .00005f);
        plot.check(2, Action.UNCHANGED, 2, .0000625f);
    }

    @Test
    public void ordinaryDiseaseMissDelegatesToGrowthAndOnlySuccessfulGrowthConsumesFertilizer() {
        Plot plot = new Plot();
        plot.soil = 11;
        plot.check(6, Action.INFECT_CENTER, 14, .00003124f);
        plot.check(6, Action.UNCHANGED, 6, .00003125f, 34, 33);
        Result result = plot.check(6, Action.GROW, 7, .00003125f, 34, 0, 256, 0);
        assertEquals(3, result.soilMetadata);
        assertEquals(11, plot.soil);
    }

    @Test
    public void invalidClimateLightingAndTargetAreRejectedWhenUsed() {
        assertThrows(IllegalArgumentException.class, () -> CropUpdateRules.diseaseProbability(1f, Float.NaN, 0));
        assertThrows(IllegalArgumentException.class, () -> CropUpdateRules.diseaseProbability(Float.NaN, .5f, 1));
        Plot plot = new Plot();
        plot.light = 16;
        assertThrows(IllegalArgumentException.class, () -> CropUpdateRules.update(false, 4, plot, new Script()));
        plot.target = 16;
        Script attempt = new Script(64, 1, 2, 1, 3, 0, 3, 2, 3, 1);
        assertThrows(IllegalArgumentException.class, () -> CropUpdateRules.update(false, 9, plot, attempt));
    }

    /** Script entries alternate as needed between a float draw and a pair of integers (bound, value). */
    private static final class Script extends Random {

        private final Number[] draws;
        private int index;

        Script(Number... draws) {
            super(0L);
            this.draws = draws;
        }

        @Override
        public float nextFloat() {
            assertTrue(index < draws.length && draws[index] instanceof Float);
            float value = draws[index++].floatValue();
            assertTrue(value >= 0f && value < 1f);
            return value;
        }

        @Override
        public int nextInt(int bound) {
            assertTrue(index + 1 < draws.length && draws[index] instanceof Integer);
            assertEquals(bound, draws[index++].intValue());
            assertTrue(draws[index] instanceof Integer);
            int value = draws[index++].intValue();
            assertTrue(value >= 0 && value < bound);
            return value;
        }

        @Override
        protected int next(int bits) {
            throw new AssertionError("Unexpected unbounded draw");
        }
    }

    private static final class Plot implements CropUpdateRules.Environment {

        private int soil = 7;
        private boolean dense;
        private float temperature = 1f;
        private int light = 15;
        private boolean water;
        private boolean dedicated;
        private boolean bloodMoon;
        private boolean opaque;
        private boolean outdoors;
        private int target = -1;
        private int targetReads;

        Result check(int crop, Action action, int metadata, Number... draws) {
            Script script = new Script(draws);
            Result result = CropUpdateRules.update(false, crop, this, script);
            assertEquals(draws.length, script.index);
            assertEquals(action, result.action);
            assertEquals(metadata, result.cropMetadata);
            if (action != Action.GROW) assertEquals(soil, result.soilMetadata);
            return result;
        }

        @Override
        public int farmlandMetadata(int dx, int dz) {
            if (dx == 0 && dz == 0) return soil;
            return dense ? 7 : -1;
        }

        @Override
        public boolean sameCrop(int dx, int dz) {
            return dense;
        }

        @Override
        public float temperature() {
            return temperature;
        }

        @Override
        public float rainfall() {
            return .85f;
        }

        @Override
        public int blockLightAbove() {
            return light;
        }

        @Override
        public boolean nearbyWater() {
            return water;
        }

        @Override
        public boolean dedicatedServer() {
            return dedicated;
        }

        @Override
        public boolean bloodMoonNight() {
            return bloodMoon;
        }

        @Override
        public boolean standardOpaqueAbove() {
            return opaque;
        }

        @Override
        public boolean outdoors() {
            return outdoors;
        }

        @Override
        public int liveCropMetadata(int dx, int dy, int dz) {
            targetReads++;
            assertEquals(-1, dx);
            assertEquals(1, dy);
            assertEquals(0, dz);
            return target;
        }
    }
}
