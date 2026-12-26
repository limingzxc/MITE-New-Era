package com.github.limingzxc.mitenewera.world.farm;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Random;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.farm.CropGrowthRules.Evaluation;
import com.github.limingzxc.mitenewera.world.farm.CropGrowthRules.Result;

public class CropGrowthRulesTest {

    @Test
    public void wa07ChecksDenseGrowthBoundsAndTheSeparateFertilizerDraw() {
        Plot plot = new Plot();
        for (int[] row : plot.soil) Arrays.fill(row, 7);
        for (boolean[] row : plot.crops) Arrays.fill(row, true);
        Evaluation plain = CropGrowthRules.evaluate(plot, 1f);
        assertEquals(1.25f, plain.rate(), 0f);
        checkRoll(plain, 6, 15, 6, 7, 21, 20);
        checkRoll(plain, 6, 15, 7, 7, 21, 0, 256, 0);

        plot.soil[1][1] = 15;
        Evaluation fed = CropGrowthRules.evaluate(plot, 1f);
        assertEquals(1.875f, fed.rate(), 0f);
        checkRoll(fed, 3, 15, 3, 15, 14, 13);
        checkRoll(fed, 3, 15, 4, 15, 14, 0, 256, 255);
        checkRoll(fed, 3, 15, 4, 7, 14, 0, 256, 0);
        assertEquals(7, plain.soilMetadata());
        assertEquals(15, fed.soilMetadata());
        assertEquals(15, plot.soil[1][1]);
    }

    @Test
    public void isolatedPlantAndDryFertilizedNeighborUseDifferentPartsOfSoilMetadata() {
        Plot plot = new Plot();
        Evaluation isolated = CropGrowthRules.evaluate(plot, 1f);
        assertEquals(.5f, isolated.rate(), 0f);
        checkRoll(isolated, 0, 15, 0, 7, 51, 50);
        plot.soil[0][0] = 0;
        assertEquals(.53125f, plot.rate(), 0f);
        plot.soil[0][0] = 8;
        assertEquals(.59375f, plot.rate(), 0f);
        plot.soil[0][0] = 1;
        assertEquals(.59375f, plot.rate(), 0f);
    }

    @Test
    public void dryCenterEvenWhenFertilizedSkipsNeighborQueriesAndAllDraws() {
        Plot plot = new Plot();
        plot.soil[1][1] = 8;
        plot.soil[0][0] = 16;
        Evaluation dry = CropGrowthRules.evaluate(plot, 1f);
        assertEquals(0f, dry.rate(), 0f);
        checkRoll(dry, 0, 15, 0, 8);
    }

    @Test
    public void oneNeighborMustConnectBeyondTheCenterInAnyOfThreeDirections() {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (Math.abs(dx) + Math.abs(dz) != 1) continue;
                Plot plot = new Plot();
                plot.plant(dx, dz);
                assertEquals(.890625f, plot.rate(), 0f);
                plot.plant(2 * dx, 2 * dz);
                assertEquals(1.1875f, plot.rate(), 0f);
                for (int side : new int[] { -1, 1 }) {
                    Plot turn = new Plot();
                    turn.plant(dx, dz);
                    turn.plant(dx + side * dz, dz + side * dx);
                    // The connected diagonal independently halves the rate.
                    assertEquals(.6875f, turn.rate(), 0f);
                }
            }
        }
    }

    @Test
    public void crowdingAndFourWayConnectivityAreIndependent() {
        Plot plot = new Plot();
        plot.plant(-1, 0);
        plot.plant(1, 0);
        assertEquals(1.375f, plot.rate(), 0f);
        plot.plant(0, 1);
        assertEquals(.78125f, plot.rate(), 0f);

        Plot corner = new Plot();
        corner.plant(1, 1);
        assertEquals(.296875f, corner.rate(), 0f);
        corner.plant(-1, 0);
        // A diagonal on the opposite side does not connect the lone west neighbor.
        assertEquals(.515625f, corner.rate(), 0f);
    }

    @Test
    public void ordinaryTemperaturePlateauAndBothToleranceEndpointsAreInclusive() {
        Plot plot = new Plot();
        for (float value : new float[] { -.2f, 2.2f, -3f, 4f }) {
            Evaluation extreme = CropGrowthRules.evaluate(plot, value);
            assertEquals(0f, extreme.rate(), 0f);
            checkRoll(extreme, 1, 15, 1, 7);
        }
        for (float value : new float[] { .8f, 1f, 1.2f }) {
            Evaluation optimum = CropGrowthRules.evaluate(plot, value);
            assertEquals(.5f, optimum.rate(), 0f);
        }
        for (float value : new float[] { .3f, 1.7f }) {
            Evaluation shoulder = CropGrowthRules.evaluate(plot, value);
            assertEquals(.25f, shoulder.rate(), .000001f);
        }
    }

    @Test
    public void growthAndDiseaseBitsRemainIndependentAndIneligibleCropsConsumeNoRandomness() {
        Evaluation wet = CropGrowthRules.evaluate(new Plot(), 1f);
        assertFalse(CropGrowthRules.mature(6));
        assertTrue(CropGrowthRules.mature(7));
        assertTrue(CropGrowthRules.mature(15));
        assertEquals(6, CropGrowthRules.growth(14));
        assertTrue(CropGrowthRules.diseased(14));
        assertFalse(CropGrowthRules.diseased(6));
        checkRoll(wet, 6, 14, 6, 7);
        checkRoll(wet, 6, 0, 6, 7);
        for (int crop = 7; crop <= 15; crop++) checkRoll(wet, crop, 15, crop, 7);
    }

    @Test
    public void invalidProjectInputsAreRejectedBeforeRandomness() {
        Plot plot = new Plot();
        Evaluation wet = CropGrowthRules.evaluate(plot, 1f);
        Draws none = new Draws();
        for (int value : new int[] { -1, 16 }) {
            assertThrows(IllegalArgumentException.class, () -> wet.roll(value, 15, none));
            assertThrows(IllegalArgumentException.class, () -> wet.roll(0, value, none));
            assertThrows(IllegalArgumentException.class, () -> CropGrowthRules.growth(value));
        }
        assertThrows(IllegalArgumentException.class, () -> CropGrowthRules.evaluate(plot, Float.NaN));
        assertThrows(IllegalArgumentException.class, () -> CropGrowthRules.evaluate(plot, Float.POSITIVE_INFINITY));
        plot.soil[2][1] = 16;
        assertThrows(IllegalArgumentException.class, () -> plot.rate());
        plot.soil[2][1] = -2;
        assertThrows(IllegalArgumentException.class, () -> plot.rate());
        plot.soil[2][1] = -1;
        plot.soil[1][1] = -1;
        assertThrows(IllegalArgumentException.class, () -> plot.rate());
    }

    private static void checkRoll(Evaluation evaluation, int crop, int light, int after, int soil, int... script) {
        Draws draws = new Draws(script);
        Result result = evaluation.roll(crop, light, draws);
        assertEquals(after, result.cropMetadata());
        assertEquals(soil, result.soilMetadata());
        assertEquals(script.length, draws.index);
    }

    private static final class Draws extends Random {

        private final int[] script;
        private int index;

        Draws(int... script) {
            super(0L);
            this.script = script;
        }

        @Override
        public int nextInt(int bound) {
            assertTrue("Unexpected draw", index + 1 < script.length);
            assertEquals(script[index++], bound);
            int value = script[index++];
            assertTrue(value >= 0 && value < bound);
            return value;
        }

        @Override
        protected int next(int bits) {
            throw new AssertionError("Unexpected unbounded draw");
        }
    }

    private static final class Plot implements CropGrowthRules.Field {

        private final int[][] soil = new int[3][3];
        private final boolean[][] crops = new boolean[5][5];

        Plot() {
            for (int[] row : soil) Arrays.fill(row, -1);
            plant(0, 0);
        }

        void plant(int x, int z) {
            crops[x + 2][z + 2] = true;
            if (Math.abs(x) <= 1 && Math.abs(z) <= 1) soil[x + 1][z + 1] = 7;
        }

        float rate() {
            Evaluation result = CropGrowthRules.evaluate(this, 1f);
            return result.rate();
        }

        @Override
        public int farmlandMetadata(int dx, int dz) {
            return soil[dx + 1][dz + 1];
        }

        @Override
        public boolean sameCrop(int dx, int dz) {
            return crops[dx + 2][dz + 2];
        }
    }
}
