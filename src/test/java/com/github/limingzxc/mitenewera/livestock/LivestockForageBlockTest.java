package com.github.limingzxc.mitenewera.livestock;

import static com.github.limingzxc.mitenewera.livestock.LivestockBreedingRules.COW;
import static com.github.limingzxc.mitenewera.livestock.LivestockBreedingRules.SHEEP;
import static com.github.limingzxc.mitenewera.livestock.LivestockForageBlock.GRASS;
import static com.github.limingzxc.mitenewera.livestock.LivestockForageBlock.OTHER;
import static com.github.limingzxc.mitenewera.livestock.LivestockForageBlock.PLANT_YELLOW;
import static com.github.limingzxc.mitenewera.livestock.LivestockForageBlock.TALL_GRASS;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class LivestockForageBlockTest {

    @Test
    public void cowsReplaceGrassWithYellowPlants() {
        assertFalse(GRASS.isFoodFor(COW, 1.75, 0, 0, 0));
        assertTrue(TALL_GRASS.isFoodFor(COW, 1.75, 0, 0, 0));
        assertTrue(PLANT_YELLOW.isFoodFor(COW, 1.75, 0, 0, 0));
        assertFalse(OTHER.isFoodFor(COW, 1.75, 0, 0, 0));
    }

    @Test
    public void defaultLivestockAcceptOnlyGrassAndTallGrass() {
        for (LivestockBreedingRules species : LivestockBreedingRules.values()) {
            if (species == COW) {
                continue;
            }
            assertTrue(species.name(), GRASS.isFoodFor(species, 1.75, 0, 0, 0));
            assertTrue(species.name(), TALL_GRASS.isFoodFor(species, 1.75, 0, 0, 0));
            assertFalse(species.name(), PLANT_YELLOW.isFoodFor(species, 1.75, 0, 0, 0));
            assertFalse(species.name(), OTHER.isFoodFor(species, 1.75, 0, 0, 0));
        }
    }

    @Test
    public void horizontalRangeIncludesEveryEdgeAndCorner() {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                assertTrue(TALL_GRASS.isFoodFor(SHEEP, 1.75, dx, -1, dz));
                assertTrue(PLANT_YELLOW.isFoodFor(COW, 1.75, dx, 1, dz));
            }
        }
    }

    @Test
    public void eitherHorizontalAxisCanExcludeAnEdibleBlock() {
        for (int outside : new int[] { -2, 2, Integer.MIN_VALUE, Integer.MAX_VALUE }) {
            assertFalse(TALL_GRASS.isFoodFor(SHEEP, 1.75, outside, 0, 0));
            assertFalse(TALL_GRASS.isFoodFor(SHEEP, 1.75, 0, 0, outside));
            assertFalse(PLANT_YELLOW.isFoodFor(COW, 1.75, outside, 1, 1));
            assertFalse(PLANT_YELLOW.isFoodFor(COW, 1.75, -1, 1, outside));
        }
    }

    @Test
    public void verticalRangeIncludesMinusOneThroughFlooredHeight() {
        assertFalse(GRASS.isFoodFor(SHEEP, 1.75, 0, -2, 0));
        assertTrue(GRASS.isFoodFor(SHEEP, 1.75, 0, -1, 0));
        assertTrue(GRASS.isFoodFor(SHEEP, 1.75, 0, 0, 0));
        assertTrue(GRASS.isFoodFor(SHEEP, 1.75, 0, 1, 0));
        assertFalse(GRASS.isFoodFor(SHEEP, 1.75, 0, 2, 0));
    }

    @Test
    public void upperLayerChangesAtTheIntegerHeight() {
        assertTrue(TALL_GRASS.isFoodFor(COW, .75, 0, 0, 0));
        assertFalse(TALL_GRASS.isFoodFor(COW, .75, 0, 1, 0));
        assertFalse(TALL_GRASS.isFoodFor(COW, Math.nextDown(2.0), 0, 2, 0));
        assertTrue(TALL_GRASS.isFoodFor(COW, 2.0, 0, 2, 0));
        assertFalse(TALL_GRASS.isFoodFor(COW, 2.0, 0, 3, 0));
    }

    @Test
    public void missingSpeciesCannotUseTheDefaultDiet() {
        assertThrows(NullPointerException.class, () -> GRASS.isFoodFor(null, 1.75, 0, 0, 0));
    }

    @Test
    public void heightMustBeFiniteAndNonnegative() {
        assertTrue(GRASS.isFoodFor(SHEEP, 0, 0, 0, 0));
        for (double height : new double[] { -.1, Double.NaN, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY }) {
            assertThrows(IllegalArgumentException.class, () -> GRASS.isFoodFor(SHEEP, height, 0, 0, 0));
        }
    }
}
