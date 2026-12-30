package com.github.limingzxc.mitenewera.world.agriculture;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.agriculture.FarmlandHydration.Neighborhood;
import com.github.limingzxc.mitenewera.world.agriculture.FarmlandHydration.Source;

public class FarmlandHydrationTest {

    @Test
    public void wa11WaterFourBlocksAwayHydratesFertilizedSoilButFiveDoesNot() {
        assertEquals(15, FarmlandHydration.applyNearbyWater(9, single(Source.WATER, 4, 1, 0)));
        assertEquals(9, FarmlandHydration.applyNearbyWater(9, single(Source.WATER, 5, 1, 0)));
    }

    @Test
    public void waterIncludesBoxCornersOnBothLayers() {
        assertTrue(FarmlandHydration.hasNearbyWater(single(Source.WATER, -4, 0, 4)));
        assertTrue(FarmlandHydration.hasNearbyWater(single(Source.WATER, 4, 1, -4)));
        assertFalse(FarmlandHydration.hasNearbyWater(single(Source.WATER, 0, 0, -5)));
    }

    @Test
    public void snowLayersSnowBlocksAndIceUseTheSmallerBox() {
        for (Source source : new Source[] { Source.SNOW_LAYER, Source.SNOW_BLOCK, Source.ICE }) {
            assertEquals(7, FarmlandHydration.applyNearbyWater(0, single(source, -1, 0, 1)));
            assertEquals(15, FarmlandHydration.applyNearbyWater(8, single(source, 1, 1, -1)));
            assertFalse(FarmlandHydration.hasNearbyWater(single(source, 2, 0, 0)));
            assertFalse(FarmlandHydration.hasNearbyWater(single(source, 0, 1, -2)));
        }
    }

    @Test
    public void sourcesBelowOrTwoLayersAboveDoNotHydrate() {
        for (Source source : Source.values()) {
            assertFalse(FarmlandHydration.hasNearbyWater(single(source, 0, -1, 0)));
            assertFalse(FarmlandHydration.hasNearbyWater(single(source, 0, 2, 0)));
        }
    }

    @Test
    public void outOfRangeIceDoesNotHideAValidWaterSource() {
        Neighborhood mixed = (x, y, z) -> {
            if (x == -4 && y == 0 && z == -4) {
                return Source.ICE;
            }
            return x == 4 && y == 1 && z == 4 ? Source.WATER : Source.NONE;
        };
        assertTrue(FarmlandHydration.hasNearbyWater(mixed));
    }

    @Test
    public void allMetadataValuesKeepFertilizerAndRepeatedHydrationIsStable() {
        Neighborhood water = single(Source.WATER, 0, 1, 0);
        Neighborhood empty = (x, y, z) -> Source.NONE;
        for (int metadata = 0; metadata < 16; metadata++) {
            assertEquals(metadata, FarmlandHydration.applyNearbyWater(metadata, empty));
            int hydrated = FarmlandHydration.applyNearbyWater(metadata, water);
            assertEquals(metadata < 8 ? 7 : 15, hydrated);
            assertEquals(hydrated, FarmlandHydration.applyNearbyWater(hydrated, water));
        }
    }

    @Test
    public void invalidMetadataIsRejectedBeforeSampling() {
        Neighborhood unreadable = (x, y, z) -> { throw new AssertionError("Unexpected neighborhood query"); };
        assertThrows(IllegalArgumentException.class, () -> FarmlandHydration.applyNearbyWater(-1, unreadable));
        assertThrows(IllegalArgumentException.class, () -> FarmlandHydration.applyNearbyWater(16, unreadable));
    }

    @Test
    public void missingSamplesAreNotTreatedAsDryGround() {
        assertThrows(NullPointerException.class, () -> FarmlandHydration.hasNearbyWater(null));
        assertThrows(NullPointerException.class, () -> FarmlandHydration.hasNearbyWater((x, y, z) -> null));
    }

    private static Neighborhood single(Source source, int x, int y, int z) {
        return (dx, dy, dz) -> dx == x && dy == y && dz == z ? source : Source.NONE;
    }
}
