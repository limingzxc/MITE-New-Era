package com.github.limingzxc.mitenewera.livestock;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.github.limingzxc.mitenewera.livestock.LivestockWaterRules.Source;

public class LivestockWaterRulesTest {

    private static final double EYE_Y = 65.25;

    @Test
    public void horizontalRangeIncludesAllFourCorners() {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                assertTrue("dx=" + dx + ", dz=" + dz, waterAt(dx, 0, dz, 1.75));
            }
        }
    }

    @Test
    public void exceedingEitherHorizontalLimitExcludesWater() {
        for (int offset : new int[] { -2, 2, Integer.MIN_VALUE, Integer.MAX_VALUE }) {
            assertFalse(waterAt(offset, 0, 0, 1.75));
            assertFalse(waterAt(0, 0, offset, 1.75));
        }
    }

    @Test
    public void verticalRangeIncludesMinusOneAndFlooredHeight() {
        assertFalse(waterAt(0, -2, 0, 1.75));
        assertTrue(waterAt(0, -1, 0, 1.75));
        assertTrue(waterAt(0, 1, 0, 1.75));
        assertFalse(waterAt(0, 2, 0, 1.75));
        assertTrue(waterAt(0, 2, 0, 2.0));
    }

    @Test
    public void nextLayerBecomesReachableAtAnIntegralHeight() {
        double shortHeight = Math.nextDown(1.0);
        assertTrue(waterAt(0, 0, 0, shortHeight));
        assertFalse(waterAt(0, 1, 0, shortHeight));
        assertTrue(waterAt(0, 1, 0, 1.0));
    }

    @Test
    public void waterAndBothFormsOfSnowIgnoreTheCauldronHeightCheck() {
        assertTrue(uncovered(Source.WATER, EYE_Y + 1));
        assertTrue(uncovered(Source.SNOW, EYE_Y + 1));
        assertTrue(uncovered(Source.SNOW_BLOCK, EYE_Y + 1));
        assertFalse(uncovered(Source.OTHER, EYE_Y - 1));
    }

    @Test
    public void onlyAFlatAndSolidBottomDirectlyAboveBlocksEachSource() {
        Source[] sources = { Source.WATER, Source.SNOW, Source.SNOW_BLOCK, Source.CAULDRON_WITH_WATER };
        for (Source source : sources) {
            assertTrue(source.name(), withBottomAbove(source, false, false));
            assertTrue(source.name(), withBottomAbove(source, true, false));
            assertTrue(source.name(), withBottomAbove(source, false, true));
            assertFalse(source.name(), withBottomAbove(source, true, true));
        }
    }

    @Test
    public void anEmptyCauldronBelowTheEyesIsNotDrinkable() {
        assertFalse(uncovered(Source.EMPTY_CAULDRON, EYE_Y - 1));
    }

    @Test
    public void aCauldronWithWaterMustBeStrictlyBelowTheEyes() {
        assertTrue(uncovered(Source.CAULDRON_WITH_WATER, Math.nextDown(EYE_Y)));
        assertFalse(uncovered(Source.CAULDRON_WITH_WATER, EYE_Y));
        assertFalse(uncovered(Source.CAULDRON_WITH_WATER, Math.nextUp(EYE_Y)));
    }

    @Test
    public void changingOnlyEyeLevelCanMakeTheSameCauldronReachable() {
        Source source = Source.CAULDRON_WITH_WATER;
        assertFalse(LivestockWaterRules.isDrinkable(0, 0, 0, 1.75, false, false, source, 65, 65));
        assertTrue(LivestockWaterRules.isDrinkable(0, 0, 0, 1.75, false, false, source, 65, Math.nextUp(65.0)));
    }

    @Test
    public void aReachableCauldronStillRequiresAnInRangeCell() {
        assertTrue(cauldronAt(-1, 1, 1));
        assertFalse(cauldronAt(-2, 1, 1));
        assertFalse(cauldronAt(-1, 2, 1));
        assertFalse(cauldronAt(-1, 1, 2));
    }

    private static boolean waterAt(int dx, int dy, int dz, double height) {
        return LivestockWaterRules.isDrinkable(dx, dy, dz, height, false, false, Source.WATER, 0, EYE_Y);
    }

    private static boolean uncovered(Source source, double topY) {
        return LivestockWaterRules.isDrinkable(0, 0, 0, 1.75, false, false, source, topY, EYE_Y);
    }

    private static boolean withBottomAbove(Source source, boolean flat, boolean solid) {
        return LivestockWaterRules.isDrinkable(0, 0, 0, 1.75, flat, solid, source, 65, EYE_Y);
    }

    private static boolean cauldronAt(int dx, int dy, int dz) {
        return LivestockWaterRules.isDrinkable(dx, dy, dz, 1.75, false, false, Source.CAULDRON_WITH_WATER, 65, EYE_Y);
    }
}
