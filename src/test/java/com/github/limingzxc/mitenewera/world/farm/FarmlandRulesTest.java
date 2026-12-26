package com.github.limingzxc.mitenewera.world.farm;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.Random;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.farm.FarmlandRules.Block;
import com.github.limingzxc.mitenewera.world.farm.FarmlandRules.Field;
import com.github.limingzxc.mitenewera.world.farm.FarmlandRules.Update;

public class FarmlandRulesTest {

    private static final Random NO_ROLL = new Random() {

        @Override
        protected int next(int bits) {
            throw new AssertionError("Unexpected random draw");
        }
    };

    private static final Plot EMPTY = new Plot(0, 0, 0, Block.OTHER);

    @Test
    public void allMetadataRetainFertilizerAndSplitIntoEightMoistureLevels() {
        for (int meta = 0; meta <= 15; meta++) {
            assertEquals(meta % 8, FarmlandRules.moisture(meta));
            assertEquals(meta >= 8, FarmlandRules.fertilized(meta));
            assertEquals(meta < 8 ? 7 : 15, tick(meta, new Plot(-4, 0, 4, Block.WATER)).soilMetadata());
        }
    }

    @Test
    public void wa11WaterUsesTheFullBoxAndTakesPriorityOverRain() {
        Plot corner = new Plot(4, 1, -4, Block.WATER);
        corner.rain = true;
        Update wet = tick(9, corner);
        assertEquals(15, wet.soilMetadata());
        assertFalse(wet.eligibleForDirt());
        assertEquals(0, corner.rainChecks);
        assertFalse(FarmlandRules.nearbyWater(new Plot(5, 1, 0, Block.WATER)));
        assertFalse(FarmlandRules.nearbyWater(new Plot(0, 0, -5, Block.WATER)));
        assertFalse(FarmlandRules.nearbyWater(new Plot(1, -1, 0, Block.WATER)));
        assertFalse(FarmlandRules.nearbyWater(new Plot(0, 2, 0, Block.WATER)));
    }

    @Test
    public void snowAndIceUseOnlyTheInnerBoxOnBothPlanes() {
        for (Block block : new Block[] { Block.SNOW, Block.SNOW_BLOCK, Block.ICE }) {
            for (int y = 0; y <= 1; y++) {
                assertEquals(7, tick(0, new Plot(-1, y, 1, block)).soilMetadata());
                assertFalse(FarmlandRules.nearbyWater(new Plot(2, y, 0, block)));
                assertFalse(FarmlandRules.nearbyWater(new Plot(0, y, -2, block)));
            }
        }
    }

    @Test
    public void reachableRainAddsOneWithoutOverflowOrDirt() {
        Plot plot = new Plot(5, 1, 0, Block.WATER);
        plot.rain = true;
        for (int meta = 0; meta <= 15; meta++) {
            Update update = tick(meta, plot);
            assertEquals(meta % 8 == 7 ? meta : meta + 1, update.soilMetadata());
            assertFalse(update.eligibleForDirt());
        }
    }

    @Test
    public void dryingUsesStrictHumidityThresholdAndHasNoUpperCap() {
        assertEquals(0f, FarmlandRules.dryingChance(.15f, .85f), 0f);
        assertEquals(0f, FarmlandRules.dryingChance(-1f, 1f), 0f);
        assertEquals(.85f, FarmlandRules.dryingChance(1f, .85f), .000001f);
        assertEquals(.35f, FarmlandRules.dryingChance(1f, Math.nextUp(.85f)), .000001f);
        assertEquals(1.45f, FarmlandRules.dryingChance(1.6f, 0f), .000001f);
        assertEquals(
            14,
            FarmlandRules.update(15, EMPTY, 1.6f, 0f, roll(Math.nextDown(1f)))
                .soilMetadata());
    }

    @Test
    public void dryingByOnePreservesFertilizerAndDoesNotImmediatelyConvert() {
        float chance = FarmlandRules.dryingChance(1f, 1f);
        assertEquals(
            9,
            FarmlandRules.update(9, EMPTY, 1f, 1f, roll(chance))
                .soilMetadata());
        Update dry = FarmlandRules.update(9, EMPTY, 1f, 1f, roll(Math.nextDown(chance)));
        assertEquals(8, dry.soilMetadata());
        assertFalse(dry.eligibleForDirt());
        assertTrue(tick(dry.soilMetadata(), EMPTY).eligibleForDirt());
    }

    @Test
    public void drySoilRequiresAirAndNoCropOrStemOnTheUpperPlane() {
        assertTrue(tick(0, EMPTY).eligibleForDirt());
        assertFalse(tick(0, new Plot(0, 1, 0, Block.OTHER)).eligibleForDirt());
        for (Block plant : new Block[] { Block.CROP, Block.STEM }) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    assertFalse(tick(8, new Plot(dx, 1, dz, plant)).eligibleForDirt());
                }
            }
            assertTrue(tick(0, new Plot(2, 1, 0, plant)).eligibleForDirt());
            assertTrue(tick(0, new Plot(1, 0, 0, plant)).eligibleForDirt());
        }
    }

    @Test
    public void invalidClimateAndMetadataAreRejectedBeforeDrawing() {
        for (int meta : new int[] { -1, 16 }) {
            assertThrows(IllegalArgumentException.class, () -> tick(meta, EMPTY));
            assertThrows(IllegalArgumentException.class, () -> FarmlandRules.fertilized(meta));
        }
        for (float bad : new float[] { Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY }) {
            assertThrows(IllegalArgumentException.class, () -> FarmlandRules.update(1, EMPTY, bad, 0, NO_ROLL));
            assertThrows(IllegalArgumentException.class, () -> FarmlandRules.update(1, EMPTY, 0, bad, NO_ROLL));
        }
        assertThrows(NullPointerException.class, () -> tick(0, null));
        assertThrows(NullPointerException.class, () -> tick(0, new Plot(1, 0, 0, null)));
        assertThrows(NullPointerException.class, () -> FarmlandRules.update(1, EMPTY, 1, 0, null));
    }

    private static Update tick(int metadata, Plot plot) {
        return FarmlandRules.update(metadata, plot, 1f, 0f, NO_ROLL);
    }

    private static Random roll(final float value) {
        return new Random() {

            boolean drawn;

            @Override
            public float nextFloat() {
                assertFalse(drawn);
                drawn = true;
                return value;
            }
        };
    }

    private static final class Plot implements Field {

        final int x, y, z;
        final Block value;
        boolean rain;
        int rainChecks;

        Plot(int x, int y, int z, Block value) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.value = value;
        }

        @Override
        public Block block(int dx, int dy, int dz) {
            return dx == x && dy == y && dz == z ? value : Block.AIR;
        }

        @Override
        public boolean rainReachesAbove() {
            rainChecks++;
            return rain;
        }
    }
}
