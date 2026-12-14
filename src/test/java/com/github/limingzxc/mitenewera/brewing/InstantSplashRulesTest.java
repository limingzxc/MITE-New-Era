package com.github.limingzxc.mitenewera.brewing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.util.OptionalDouble;

import org.junit.Test;

/** G02-16 / ADV-007. Each candidate is already inside the search box. */
public class InstantSplashRulesTest {

    private static final InstantSplashRules OTHER = new InstantSplashRules(false, false, false, false, false);

    @Test
    public void attenuatesByLinearDistance() {
        assertEquals(OptionalDouble.of(1.0), OTHER.requestedFactor(false, 0.0, false));
        assertEquals(OptionalDouble.of(0.625), OTHER.requestedFactor(false, 2.25, false));
        assertEquals(OptionalDouble.of(0.25), OTHER.requestedFactor(true, 9.0, false));
    }

    @Test
    public void directHitRequestsFullFactorForEitherEffect() {
        assertEquals(OptionalDouble.of(1.0), OTHER.requestedFactor(false, 9.0, true));
        assertEquals(OptionalDouble.of(1.0), OTHER.requestedFactor(true, 9.0, true));
    }

    @Test
    public void tinyFactorSurvivesWithoutADurationThreshold() {
        double inside = Math.nextDown(16.0);
        assertEquals(OptionalDouble.of(1.0 - Math.nextDown(1.0)), OTHER.requestedFactor(true, inside, false));
        assertEquals(OptionalDouble.of(1.0), OTHER.requestedFactor(false, inside, true));
    }

    @Test
    public void radiusExcludesEvenDirectHits() {
        for (double squared : new double[] { 16.0, Math.nextUp(16.0), 25.0 }) {
            assertEquals(OptionalDouble.empty(), OTHER.requestedFactor(false, squared, false));
            assertEquals(OptionalDouble.empty(), OTHER.requestedFactor(false, squared, true));
            assertEquals(OptionalDouble.empty(), OTHER.requestedFactor(true, squared, false));
            assertEquals(OptionalDouble.empty(), OTHER.requestedFactor(true, squared, true));
        }
    }

    @Test
    public void nonPlayerSelfBlocksOnlyBadEffects() {
        InstantSplashRules self = new InstantSplashRules(false, true, false, false, false);
        InstantSplashRules witchSelf = new InstantSplashRules(false, true, true, false, false);
        assertEquals(OptionalDouble.empty(), self.requestedFactor(true, 9.0, false));
        assertEquals(OptionalDouble.empty(), self.requestedFactor(true, 9.0, true));
        assertEquals(OptionalDouble.empty(), witchSelf.requestedFactor(true, 9.0, true));
        assertEquals(OptionalDouble.of(0.25), self.requestedFactor(false, 9.0, false));
        assertEquals(OptionalDouble.of(1.0), self.requestedFactor(false, 9.0, true));
    }

    @Test
    public void playerSelfKeepsBothEffects() {
        InstantSplashRules self = new InstantSplashRules(true, true, false, false, false);
        assertEquals(OptionalDouble.of(0.25), self.requestedFactor(true, 9.0, false));
        assertEquals(OptionalDouble.of(0.25), self.requestedFactor(false, 9.0, false));
    }

    @Test
    public void alliedWolfBlocksOnlyBadEffectsFromWitch() {
        InstantSplashRules ally = new InstantSplashRules(false, false, true, true, true);
        assertEquals(OptionalDouble.empty(), ally.requestedFactor(true, 9.0, false));
        assertEquals(OptionalDouble.empty(), ally.requestedFactor(true, 9.0, true));
        assertEquals(OptionalDouble.of(0.25), ally.requestedFactor(false, 9.0, false));
        assertEquals(OptionalDouble.of(1.0), ally.requestedFactor(false, 9.0, true));
    }

    @Test
    public void witchWolfAndAllyFlagAreAllRequired() {
        InstantSplashRules otherThrower = new InstantSplashRules(false, false, false, true, true);
        InstantSplashRules otherSpecies = new InstantSplashRules(false, false, true, false, true);
        InstantSplashRules unmarkedWolf = new InstantSplashRules(false, false, true, true, false);
        assertEquals(OptionalDouble.of(0.25), otherThrower.requestedFactor(true, 9.0, false));
        assertEquals(OptionalDouble.of(0.25), otherSpecies.requestedFactor(true, 9.0, false));
        assertEquals(OptionalDouble.of(0.25), unmarkedWolf.requestedFactor(true, 9.0, false));
    }

    @Test
    public void rejectsInvalidSquaredDistance() {
        for (double squared : new double[] { -1.0, Double.NaN, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY }) {
            assertThrows(IllegalArgumentException.class, () -> OTHER.requestedFactor(false, squared, false));
            assertThrows(IllegalArgumentException.class, () -> OTHER.requestedFactor(true, squared, true));
        }
    }
}
