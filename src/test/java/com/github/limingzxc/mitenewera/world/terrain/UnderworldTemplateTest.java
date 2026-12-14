package com.github.limingzxc.mitenewera.world.terrain;

import static com.github.limingzxc.mitenewera.world.terrain.UnderworldTemplate.Material.AIR;
import static com.github.limingzxc.mitenewera.world.terrain.UnderworldTemplate.Material.STILL_WATER;
import static com.github.limingzxc.mitenewera.world.terrain.UnderworldTemplate.Material.STONE;
import static com.github.limingzxc.mitenewera.world.terrain.UnderworldTemplate.materialAt;
import static com.github.limingzxc.mitenewera.world.terrain.UnderworldTemplate.worldY;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

/** G04-10 / WORLD-012. Densities are supplied directly, before any outer terrain is generated. */
public class UnderworldTemplateTest {

    @Test
    public void evenTheSmallestPositiveDensityTakesPriorityOverWaterAndAir() {
        for (int y : new int[] { 0, 23, 24, 127 }) {
            assertEquals(STONE, materialAt(y, Double.MIN_VALUE));
            assertEquals(STONE, materialAt(y, 1.0));
        }
    }

    @Test
    public void bothZerosAndNegativeDensitiesUseTheUnshiftedWaterline() {
        for (double density : new double[] { -1.0, -Double.MIN_VALUE, -0.0, 0.0 }) {
            assertEquals(STILL_WATER, materialAt(0, density));
            assertEquals(STILL_WATER, materialAt(23, density));
            assertEquals(AIR, materialAt(24, density));
            assertEquals(AIR, materialAt(127, density));
        }
    }

    @Test
    public void waterAndStoneAtTemplateTwentyShareWorldHeightOneForty() {
        assertEquals(STILL_WATER, materialAt(20, -1.0));
        assertEquals(STONE, materialAt(20, 1.0));
        assertEquals(140, worldY(20));
    }

    @Test
    public void allLayersTranslateOnceWithoutGaps() {
        assertEquals(120, worldY(0));
        assertEquals(143, worldY(23));
        assertEquals(144, worldY(24));
        assertEquals(247, worldY(127));
        for (int y = 0; y < 128; y++) {
            assertEquals(120, worldY(y) - y);
        }
    }

    @Test
    public void rejectsLayersOutsideTheTemplateBeforeSamplingOrTranslating() {
        for (int y : new int[] { Integer.MIN_VALUE, -1, 128, Integer.MAX_VALUE }) {
            assertThrows(IllegalArgumentException.class, () -> materialAt(y, 1.0));
            assertThrows(IllegalArgumentException.class, () -> materialAt(y, 0.0));
            assertThrows(IllegalArgumentException.class, () -> worldY(y));
        }
    }

    @Test
    public void rejectsNonFiniteDensities() {
        for (double density : new double[] { Double.NEGATIVE_INFINITY, Double.NaN, Double.POSITIVE_INFINITY }) {
            assertThrows(IllegalArgumentException.class, () -> materialAt(23, density));
        }
    }
}
