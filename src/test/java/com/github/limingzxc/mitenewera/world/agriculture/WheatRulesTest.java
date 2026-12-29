package com.github.limingzxc.mitenewera.world.agriculture;

import static org.junit.Assert.assertEquals;

import java.util.Random;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.agriculture.WheatRules.Change;
import com.github.limingzxc.mitenewera.world.agriculture.WheatRules.Yield;

public class WheatRulesTest {

    private static class Patch implements WheatRules.Field {

        int center = 7, other = -1;
        boolean[][] neighbors = new boolean[5][5];

        @Override
        public int soil(int x, int z) {
            return x == 0 && z == 0 ? center : other;
        }

        @Override
        public boolean wheat(int x, int z) {
            return neighbors[2 + x][2 + z];
        }

        void plant(int x, int z) {
            neighbors[2 + x][2 + z] = true;
        }
    }

    private static class Draws extends Random {

        int calls;
        final float value;
        int[] bounds;

        Draws(float value, int... bounds) {
            this.value = value;
            this.bounds = bounds;
        }

        @Override
        public int nextInt(int bound) {
            assertEquals(bounds[calls++], bound);
            return 0;
        }

        @Override
        public float nextFloat() {
            return value;
        }

        @Override
        public boolean nextBoolean() {
            throw new AssertionError("Unexpected spread draw");
        }
    }

    @Test
    public void moistureAndRainPreserveFertilizer() {
        assertEquals(15, WheatRules.weather(9, true, false, 1, true, null));
        assertEquals(10, WheatRules.weather(9, false, true, 1, true, null));
        assertEquals(15, WheatRules.weather(15, false, true, 1, true, null));
        assertEquals(8, WheatRules.weather(9, false, false, 1.6f, false, new Draws(.9999f)));
        assertEquals(9, WheatRules.weather(9, false, false, .65f, true, new Draws(.1f)));
        assertEquals(0, WheatRules.weather(0, false, false, 1, false, null));
    }

    @Test
    public void dryCenterNeverGrowsAndDryFertilizedNeighborsCount() {
        Patch p = new Patch();
        assertEquals(.5f, WheatRules.growth(p, 1), 0);
        p.other = 8;
        assertEquals(1.25f, WheatRules.growth(p, 1), 0);
        p.center = 8;
        assertEquals(0, WheatRules.growth(p, 1), 0);
        p.center = 15;
        assertEquals(0, WheatRules.growth(p, -.2f), 0);
        assertEquals(0, WheatRules.growth(p, 2.2f), 0);
    }

    @Test
    public void pairsLinesCornersAndDenseFieldsHaveDifferentGrowth() {
        Patch p = new Patch();
        p.plant(1, 0);
        assertEquals(.75f, WheatRules.growth(p, 1), 0);
        p.plant(2, 0);
        assertEquals(1, WheatRules.growth(p, 1), 0);
        p.plant(-1, 0);
        assertEquals(1, WheatRules.growth(p, 1), 0);
        p.plant(0, 1);
        assertEquals(.5f, WheatRules.growth(p, 1), 0);
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) p.plant(x, z);
        p.other = 7;
        assertEquals(1.25f, WheatRules.growth(p, 1), 0);
        p.center = 15;
        assertEquals(1.875f, WheatRules.growth(p, 1), 0);
    }

    @Test
    public void darknessMaturityAndDiseasePreemptGrowth() {
        for (int i = 0; i < 15; i++)
            assertEquals(Change.NONE, WheatRules.tick(6, 1, false, 1, false, i, false, false, new Draws(.8f)));
        assertEquals(Change.NONE, WheatRules.tick(7, 1, false, 1, false, 15, false, false, new Draws(.8f)));
        assertEquals(
            Change.GROW_USE_FERTILIZER,
            WheatRules.tick(6, 1.25f, false, 1, false, 15, false, false, new Draws(.8f, 21, 256)));
        assertEquals(
            Change.GROW_USE_FERTILIZER,
            WheatRules.tick(6, 1.875f, false, 1, false, 15, false, false, new Draws(.8f, 14, 256)));
        assertEquals(
            Change.GROW_USE_FERTILIZER,
            WheatRules.tick(6, .5f, false, 1, false, 15, false, false, new Draws(.8f, 51, 256)));
        assertEquals(.00003125f, WheatRules.blightChance(1, false, 15), 0);
        assertEquals(.000046875f, WheatRules.blightChance(1, true, 15), 1e-9f);
        assertEquals(Change.BLIGHT, WheatRules.tick(6, 1, false, 1, false, 15, false, false, new Draws(0)));
        assertEquals(Change.BLIGHT, WheatRules.tick(6, 1, false, 1, false, 10, true, true, new Draws(.2f)));
        assertEquals(Change.NONE, WheatRules.tick(6, 1, false, 1, false, 10, true, false, new Draws(.2f)));
    }

    @Test
    public void droughtBeforeDiseaseAndYieldByCompleteMetadata() {
        assertEquals(Change.DIE, WheatRules.tick(6, 0, false, 1, false, 15, true, true, new Draws(.049f)));
        assertEquals(Change.DROP, WheatRules.tick(7, 0, false, 1, false, 15, true, true, new Draws(.049f)));
        assertEquals(Change.NONE, WheatRules.tick(14, 0, false, 1, false, 15, true, true, new Draws(.05f)));
        assertEquals(Change.DIE, WheatRules.tick(14, 0, true, 1, false, 15, true, true, new Draws(.05f, 64)));
        assertEquals(Change.DIE, WheatRules.tick(15, 1, false, 1, false, 15, true, true, new Draws(.05f, 64)));
        for (int i = 0; i < 16; i++)
            assertEquals(i == 0 ? Yield.SEED : i == 7 ? Yield.WHEAT : Yield.NONE, WheatRules.harvest(i));
    }
}
