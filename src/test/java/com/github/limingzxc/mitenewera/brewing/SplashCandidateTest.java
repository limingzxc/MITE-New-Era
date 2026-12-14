package com.github.limingzxc.mitenewera.brewing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.github.limingzxc.mitenewera.player.effect.SplashDurationRules.Result;

/** G02-14. Each call evaluates a single timed effect on a known candidate. */
public class SplashCandidateTest {

    private static final SplashCandidate OTHER = new SplashCandidate(false, false, false, false, false);

    private static boolean reaches(SplashCandidate target, boolean badEffect, boolean directHit) {
        return target.applicableDuration(badEffect, 1, 0, 0.03, 9.0, directHit)
            .isPresent();
    }

    @Test
    public void nonPlayerSelfBlocksOnlyBadEffectsEvenOnDirectHit() {
        SplashCandidate self = new SplashCandidate(false, true, false, false, false);
        SplashCandidate witchSelf = new SplashCandidate(false, true, true, false, false);
        assertFalse(reaches(self, true, true));
        assertFalse(reaches(self, true, false));
        assertFalse(reaches(witchSelf, true, true));
        assertTrue(reaches(self, false, true));
    }

    @Test
    public void playerSelfKeepsBothKindsOfEffect() {
        SplashCandidate self = new SplashCandidate(true, true, false, false, false);
        assertTrue(reaches(self, true, false));
        assertTrue(reaches(self, false, false));
    }

    @Test
    public void witchAllyWolfBlocksOnlyBadEffectsFromWitch() {
        SplashCandidate ally = new SplashCandidate(false, false, true, true, true);
        assertFalse(reaches(ally, true, true));
        assertFalse(reaches(ally, true, false));
        assertTrue(reaches(ally, false, false));
    }

    @Test
    public void witchWolfAndAllyFlagAreAllRequired() {
        SplashCandidate otherThrower = new SplashCandidate(false, false, false, true, true);
        SplashCandidate otherSpecies = new SplashCandidate(false, false, true, false, true);
        SplashCandidate unmarkedWolf = new SplashCandidate(false, false, true, true, false);
        assertTrue(reaches(otherThrower, true, false));
        assertTrue(reaches(otherSpecies, true, false));
        assertTrue(reaches(unmarkedWolf, true, false));
    }

    @Test
    public void ordinaryTargetKeepsDirectOrAttenuatedDurationOnce() {
        Result direct = OTHER.applicableDuration(true, 2, 1, 0.0225, 9.0, true)
            .get();
        Result indirect = OTHER.applicableDuration(true, 2, 1, 0.0225, 9.0, false)
            .get();
        assertEquals(1.0, direct.getFactor(), 0.0);
        assertEquals(82, direct.getDurationTicks());
        assertEquals(0.25, indirect.getFactor(), 0.0);
        assertEquals(21, indirect.getDurationTicks());
    }

    @Test
    public void directHitCannotBypassRadius() {
        assertTrue(
            OTHER.applicableDuration(true, 1, 0, 0.03, Math.nextDown(16.0), true)
                .isPresent());
        assertFalse(
            OTHER.applicableDuration(true, 1, 0, 0.03, 16.0, true)
                .isPresent());
        assertFalse(
            OTHER.applicableDuration(false, 1, 0, 0.03, 16.0, false)
                .isPresent());
    }

    @Test
    public void roundedTwentyFailsAndTwentyOnePassesAfterAttenuation() {
        // F = 1/4 at distance 3. 82 ticks round up from 20.5, a little farther rounds down.
        assertFalse(
            OTHER.applicableDuration(true, 1, 0, 0.03, 9.01, false)
                .isPresent());
        assertEquals(
            21,
            OTHER.applicableDuration(true, 1, 0, 0.03, 9.0, false)
                .get()
                .getDurationTicks());
    }

    @Test
    public void goodDirectHitStillRequiresMoreThanTwentyTicks() {
        SplashCandidate self = new SplashCandidate(false, true, false, false, false);
        assertFalse(
            self.applicableDuration(false, 1, 0, 0.0072, 9.0, true)
                .isPresent());
        assertEquals(
            21,
            self.applicableDuration(false, 1, 0, 0.0075, 9.0, true)
                .get()
                .getDurationTicks());
    }

    @Test
    public void invalidDurationAndDistanceInputsStayRejected() {
        assertThrows(IllegalArgumentException.class, () -> OTHER.applicableDuration(true, 0, 0, 0.03, 9.0, true));
        assertThrows(
            IllegalArgumentException.class,
            () -> OTHER.applicableDuration(false, 1, 0, 0.03, Double.NaN, true));
    }
}
