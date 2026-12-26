package com.github.limingzxc.mitenewera.world.farm;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.util.Random;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.farm.WheatHarvestRules.Cause;
import com.github.limingzxc.mitenewera.world.farm.WheatHarvestRules.Drop;
import com.github.limingzxc.mitenewera.world.farm.WheatHarvestRules.HarvestContext;
import com.github.limingzxc.mitenewera.world.farm.WheatHarvestRules.Plan;

public class WheatHarvestRulesTest {

    @Test
    public void playerDroughtAndSnowYieldOnlySeedsAtZeroOrWheatAtSeven() {
        for (Cause cause : new Cause[] { Cause.PLAYER_HARVEST, Cause.DROUGHT, Cause.SNOW }) {
            check(0, cause, false, 0f, Drop.SEED, 1f);
            for (int growth = 1; growth <= 6; growth++) check(growth, cause, false, 0f, Drop.NONE, 1f);
            check(7, cause, false, 0f, Drop.WHEAT, 1f);
        }
    }

    @Test
    public void diseasedPlantsAndUnsupportedCausesNeverDrop() {
        for (Cause cause : Cause.values()) {
            for (int crop = 8; crop <= 15; crop++) check(crop, cause, true, 1f, Drop.NONE, 1f);
        }
        for (int crop = 0; crop <= 7; crop++) check(crop, Cause.OTHER, true, 1f, Drop.NONE, 1f);
    }

    @Test
    public void selfDropAllowsSeedsButNeverMatureProduce() {
        check(0, Cause.SELF_DROP, false, 0f, Drop.SEED, 1f);
        for (int crop = 1; crop <= 7; crop++) check(crop, Cause.SELF_DROP, false, 0f, Drop.NONE, 1f);
    }

    @Test
    public void eligibleHarvestingBonusLeavesBaseCountAndSeedIntact() {
        check(7, Cause.PLAYER_HARVEST, false, 1f, Drop.WHEAT, 1f);
        check(7, Cause.PLAYER_HARVEST, true, 0f, Drop.WHEAT, 1f);
        check(7, Cause.PLAYER_HARVEST, true, .5f, Drop.WHEAT, 1.25f);
        check(7, Cause.PLAYER_HARVEST, true, 1f, Drop.WHEAT, 1.5f);
        check(0, Cause.PLAYER_HARVEST, true, 1f, Drop.SEED, 1f);
    }

    @Test
    public void droughtHandoffRetainsTheDiseaseBitUntilTheDropDecision() {
        for (int crop : new int[] { 7, 15 }) {
            CropUpdateRules.Result result = CropUpdateRules.update(false, crop, new DryPlot(), new Random() {

                @Override
                public float nextFloat() {
                    return .049f;
                }
            });
            assertEquals(CropUpdateRules.Action.DROUGHT_HARVEST_AND_REMOVE, result.action);
            check(result.cropMetadata, Cause.DROUGHT, false, 0f, crop == 7 ? Drop.WHEAT : Drop.NONE, 1f);
        }
    }

    @Test
    public void invalidMetadataCauseOrToolFractionAreRejected() {
        for (int bad : new int[] { -1, 16 }) {
            assertThrows(IllegalArgumentException.class, () -> new HarvestContext(bad, Cause.SNOW, false, 0f));
        }
        for (float bad : new float[] { -.01f, Math.nextUp(1f), Float.NaN, Float.POSITIVE_INFINITY }) {
            assertThrows(IllegalArgumentException.class, () -> new HarvestContext(7, Cause.PLAYER_HARVEST, true, bad));
        }
        assertThrows(NullPointerException.class, () -> new HarvestContext(7, null, false, 0f));
    }

    private static void check(int crop, Cause cause, boolean tool, float fraction, Drop drop, float multiplier) {
        Plan plan = WheatHarvestRules.evaluate(new HarvestContext(crop, cause, tool, fraction));
        assertEquals(drop, plan.drop);
        assertEquals(drop == Drop.NONE ? 0 : 1, plan.baseCount);
        assertEquals(multiplier, plan.multiplier, 0f);
    }

    private static final class DryPlot implements CropUpdateRules.Environment {

        @Override
        public int farmlandMetadata(int dx, int dz) {
            return 0;
        }

        @Override
        public boolean sameCrop(int dx, int dz) {
            throw new AssertionError();
        }

        @Override
        public float temperature() {
            return 1f;
        }

        @Override
        public float rainfall() {
            throw new AssertionError();
        }

        @Override
        public int blockLightAbove() {
            throw new AssertionError();
        }

        @Override
        public boolean nearbyWater() {
            return false;
        }

        @Override
        public boolean dedicatedServer() {
            throw new AssertionError();
        }

        @Override
        public boolean bloodMoonNight() {
            throw new AssertionError();
        }

        @Override
        public boolean standardOpaqueAbove() {
            throw new AssertionError();
        }

        @Override
        public boolean outdoors() {
            throw new AssertionError();
        }

        @Override
        public int liveCropMetadata(int dx, int dy, int dz) {
            throw new AssertionError();
        }
    }
}
