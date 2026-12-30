package com.github.limingzxc.mitenewera.trade;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** G03-25 / ADV-013. Each call checks one candidate against one supplied sample. */
public class TradeOfferProbabilityTest {

    @Test
    public void zeroOffersLeaveTheBaseBelowThePivotUnchanged() {
        TradeOfferProbability result = TradeOfferProbability.evaluate(0, 0.25, 0.0);
        assertEquals(0.0, result.bonus, 0.0);
        assertEquals(0.25, result.threshold, 0.0);
        assertTrue(result.hit);
        assertFalse(TradeOfferProbability.evaluate(0, 0.0, 0.0).hit);
    }

    @Test
    public void nonSquareCountKeepsTheFractionalRoot() {
        TradeOfferProbability result = TradeOfferProbability.evaluate(2, 0.25, 0.53);
        assertEquals(0.282842712474619, result.bonus, 1e-15);
        assertEquals(0.532842712474619, result.threshold, 1e-15);
        assertTrue(result.hit);
    }

    @Test
    public void atPivotOnlyTheLowerSampleHits() {
        TradeOfferProbability equal = TradeOfferProbability.evaluate(4, 0.5, 0.9);
        assertEquals(0.4, equal.bonus, 0.0);
        assertEquals(0.9, equal.threshold, 0.0);
        assertFalse(equal.hit);
        assertTrue(TradeOfferProbability.evaluate(4, 0.5, Math.nextDown(0.9)).hit);
    }

    @Test
    public void foldedThresholdExcludesEqualAndHigherSamples() {
        TradeOfferProbability equal = TradeOfferProbability.evaluate(1, 0.8, 0.8);
        assertEquals(0.8, equal.threshold, 0.0);
        assertFalse(equal.hit);
        assertTrue(TradeOfferProbability.evaluate(1, 0.8, Math.nextDown(0.8)).hit);
        assertFalse(TradeOfferProbability.evaluate(1, 0.8, 0.85).hit);
    }

    @Test
    public void negativeThresholdSurvivesTheFoldAndMissesEvenAtZero() {
        TradeOfferProbability result = TradeOfferProbability.evaluate(25, 1.0, 0.0);
        assertEquals(1.0, result.bonus, 0.0);
        assertEquals(-0.2, result.threshold, 1e-15);
        assertFalse(result.hit);
    }

    @Test
    public void justAbovePivotFoldsEvenWithNoExistingOffers() {
        TradeOfferProbability result = TradeOfferProbability.evaluate(0, Math.nextUp(0.9), Math.nextDown(0.9));
        assertEquals(Math.nextDown(0.9), result.threshold, 0.0);
        assertFalse(result.hit);
    }

    @Test
    public void rejectsNegativeOfferCount() {
        assertThrows(IllegalArgumentException.class, () -> TradeOfferProbability.evaluate(-1, 0.5, 0.0));
    }

    @Test
    public void rejectsInvalidBaseProbabilities() {
        for (double base : new double[] { -0.01, Math.nextUp(1.0), Double.NaN, Double.POSITIVE_INFINITY }) {
            assertThrows(IllegalArgumentException.class, () -> TradeOfferProbability.evaluate(0, base, 0.0));
        }
    }

    @Test
    public void rejectsSamplesOutsideTheHalfOpenInterval() {
        for (double sample : new double[] { -0.01, 1.0, Double.NaN, Double.NEGATIVE_INFINITY }) {
            assertThrows(IllegalArgumentException.class, () -> TradeOfferProbability.evaluate(0, 0.5, sample));
        }
        assertFalse(TradeOfferProbability.evaluate(0, 0.5, Math.nextDown(1.0)).hit);
    }
}
