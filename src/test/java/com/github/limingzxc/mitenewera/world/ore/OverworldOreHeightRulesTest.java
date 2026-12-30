package com.github.limingzxc.mitenewera.world.ore;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;

import java.util.Arrays;
import java.util.PrimitiveIterator;
import java.util.function.DoubleFunction;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.ore.OverworldOreHeightRules.Resource;

/** F06-01 / WORLD-015. Each script must end exactly at the accepted draw. */
public class OverworldOreHeightRulesTest {

    private static final double LAST = Math.nextDown(1.0);

    @Test
    public void highBiasDiscardsBothNumbersOnWrongOrderAndOnTies() {
        assertHeight(Resource.DIRT, 109, .2, .8, .5, .5, .8, .2);
        assertHeight(Resource.GRAVEL, 50, .25, .25, .25, .125);
        assertHeight(Resource.COAL, 76, .75, .25);
    }

    @Test
    public void goldRejectsTheFirstPairAndUsesTheCandidateOfTheSecond() {
        assertHeight(Resource.GOLD, 9, .8, .2, .2, .8);
    }

    @Test
    public void lowBiasAlsoRejectsTiesAndReplacesTheWholePair() {
        assertHeight(Resource.SILVER, 24, .5, .5, .9, .1, .25, .75);
    }

    @Test
    public void copperUpperBandUsesOneFreshDrawForTheAffineTransform() {
        assertHeight(Resource.COPPER, 51, 0, 0);
        assertHeight(Resource.COPPER, 90, Math.nextDown(.5), .5);
        assertHeight(Resource.COPPER, 128, .25, LAST);
    }

    @Test
    public void copperLowBiasNeverRepeatsTheSelectorOnRejection() {
        assertHeight(Resource.COPPER, 25, .5, .8, .2, .5, .5, .2, .8);
        assertHeight(Resource.COPPER, 0, LAST, 0, .5);
        assertHeight(Resource.COPPER, 128, .75, Math.nextDown(LAST), LAST);
    }

    @Test
    public void lapisAveragesExactlyTwoDrawsBeforeTruncation() {
        assertHeight(Resource.LAPIS, 16, .125, .375);
        assertHeight(Resource.LAPIS, 24, .25, .75);
        assertHeight(Resource.LAPIS, 24, .75, .25);
        assertHeight(Resource.LAPIS, 8, 0, 0);
        assertHeight(Resource.LAPIS, 40, LAST, LAST);
    }

    @Test
    public void everyHighBiasedHeightIsReachable() {
        assertHighRange(Resource.DIRT, 32, 128);
        assertHighRange(Resource.GRAVEL, 24, 128);
        assertHighRange(Resource.COAL, 16, 96);
    }

    @Test
    public void everyLowBiasedHeightIsReachable() {
        assertLowRange(Resource.SILVER, 96);
        assertLowRange(Resource.GOLD, 48);
        assertLowRange(Resource.IRON, 64);
        assertLowRange(Resource.MITHRIL, 32);
        assertLowRange(Resource.SILVERFISH_STONE, 24);
        assertLowRange(Resource.REDSTONE, 24);
        assertLowRange(Resource.DIAMOND, 32);
    }

    @Test
    public void copperAndLapisReachEveryHeightIncludingBothEndpoints() {
        assertEveryHeight(Resource.COPPER, 0, 128, r -> new double[] { .5, r, LAST });
        assertEveryHeight(Resource.LAPIS, 8, 40, r -> new double[] { r, r });
    }

    @Test
    public void truncatesAtTheFirstIntegerBoundaryBeforeAddingTheMinimum() {
        double boundary = 1.0 / 97;
        assertHeight(Resource.DIRT, 32, Math.nextDown(boundary), 0);
        assertHeight(Resource.DIRT, 33, boundary, 0);
    }

    @Test
    public void missingInputsFailBeforeAnyDraw() {
        assertThrows(
            IllegalArgumentException.class,
            () -> OverworldOreHeightRules.sample(null, () -> { throw new AssertionError("Unexpected draw"); }));
        assertThrows(IllegalArgumentException.class, () -> OverworldOreHeightRules.sample(Resource.GOLD, null));
    }

    @Test
    public void invalidDrawsFailImmediatelyEvenInsideARetryOrCopperBranch() {
        assertInvalid(Resource.COPPER, 1);
        assertInvalid(Resource.COPPER, .1, Double.NaN);
        assertInvalid(Resource.DIRT, -Double.MIN_VALUE);
        assertInvalid(Resource.IRON, .9, .1, .2, Double.POSITIVE_INFINITY);
        assertInvalid(Resource.LAPIS, .5, Double.NEGATIVE_INFINITY);
    }

    private static void assertHighRange(Resource resource, int min, int max) {
        assertHeight(resource, min, 0, LAST, .5, .5, Math.ulp(1.0), 0);
        assertHeight(resource, max, LAST, 0);
        assertEveryHeight(resource, min, max, r -> new double[] { r, 0 });
    }

    private static void assertLowRange(Resource resource, int max) {
        assertHeight(resource, 0, LAST, 0, .5, .5, 0, LAST);
        assertHeight(resource, max, Math.nextDown(LAST), LAST);
        assertEveryHeight(resource, 0, max, r -> new double[] { r, LAST });
    }

    private static void assertEveryHeight(Resource resource, int min, int max, DoubleFunction<double[]> script) {
        for (int y = min; y <= max; y++) {
            double midpoint = (y - min + .5) / (max - min + 1);
            assertHeight(resource, y, script.apply(midpoint));
        }
    }

    private static void assertHeight(Resource resource, int expected, double... draws) {
        PrimitiveIterator.OfDouble script = Arrays.stream(draws)
            .iterator();
        String label = resource + " " + Arrays.toString(draws);
        assertEquals(label, expected, OverworldOreHeightRules.sample(resource, script::nextDouble));
        assertFalse(label, script.hasNext());
    }

    private static void assertInvalid(Resource resource, double... draws) {
        PrimitiveIterator.OfDouble script = Arrays.stream(draws)
            .iterator();
        assertThrows(
            IllegalArgumentException.class,
            () -> OverworldOreHeightRules.sample(resource, script::nextDouble));
        assertFalse(script.hasNext());
    }
}
