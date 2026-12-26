package com.github.limingzxc.mitenewera.player.progression;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import org.junit.Test;

import com.github.limingzxc.mitenewera.player.progression.ProgressionRules.ExperienceChange;

public class ProgressionRulesTest {

    @Test
    public void all201ThresholdsMatchTheCorrectedIncrementOrderAndTheirBoundaries() {
        int cumulative = 0;
        int increment = 20;
        for (int level = 0; level <= 200; level++) {
            assertEquals("threshold " + level, cumulative, ProgressionRules.xpRequiredForLevel(level));
            assertEquals("at level " + level, level, ProgressionRules.levelForRawXp(cumulative, false));
            if (level > 0) {
                assertEquals("below level " + level, level - 1, ProgressionRules.levelForRawXp(cumulative - 1, false));
            }
            cumulative += increment;
            increment += 10;
        }
    }

    @Test
    public void sourceExamplesMapRawXpToDocumentedLevels() {
        int[] rawXp = { 0, 19, 20, 49, 50, 200, 650, 6650 };
        int[] levels = { 0, 0, 1, 1, 2, 5, 10, 35 };
        for (int index = 0; index < rawXp.length; index++) {
            assertEquals(levels[index], ProgressionRules.levelForRawXp(rawXp[index], false));
        }
    }

    @Test
    public void negativeXpUsesCeilingAndReadsExtremeValuesWithoutNegationOverflow() {
        int[] rawXp = { -1, -19, -20, -21, -30, -799, -800, -801, Integer.MIN_VALUE };
        int[] levels = { -1, -1, -1, -2, -2, -40, -40, -40, -40 };
        for (int index = 0; index < rawXp.length; index++) {
            assertEquals(levels[index], ProgressionRules.levelForRawXp(rawXp[index], false));
            assertEquals(0, ProgressionRules.levelForRawXp(rawXp[index], true));
        }
        assertEquals(5, ProgressionRules.levelForRawXp(200, true));
    }

    @Test
    public void debtBarRestartsAtEachNegativeThresholdAndStaysEmptyForCreativePlayers() {
        for (int threshold = -800; threshold < 0; threshold += 20) {
            for (int step = 0; step < 20; step++) {
                int rawXp = threshold + step;
                assertEquals(step / 20.0f, ProgressionRules.experienceProgress(rawXp, false), 0.0f);
                assertEquals(0.0f, ProgressionRules.experienceProgress(rawXp, true), 0.0f);
            }
        }
        assertEquals(0.0f, ProgressionRules.experienceProgress(Integer.MIN_VALUE, false), 0.0f);
    }

    @Test
    public void repaidDebtUsesTheNonnegativeProgressionTable() {
        for (boolean creative : new boolean[] { false, true }) {
            assertEquals(0.0f, ProgressionRules.experienceProgress(0, creative), 0.0f);
            assertEquals(0.25f, ProgressionRules.experienceProgress(5, creative), 0.0f);
            assertEquals(0.0f, ProgressionRules.experienceProgress(20, creative), 0.0f);
            assertEquals(29 / 30.0f, ProgressionRules.experienceProgress(49, creative), 0.0f);
            assertEquals(0.0f, ProgressionRules.experienceProgress(203000, creative), 0.0f);
            assertEquals(1.0f, ProgressionRules.experienceProgress(Integer.MAX_VALUE, creative), 0.0f);
        }
    }

    @Test
    public void highestDocumentedLevelIs200AndFurtherThresholdsUseSentinel() {
        assertEquals(203000, ProgressionRules.xpRequiredForLevel(200));
        assertEquals(200, ProgressionRules.levelForRawXp(203001, false));
        assertEquals(200, ProgressionRules.levelForRawXp(Integer.MAX_VALUE, false));
        assertEquals(Integer.MAX_VALUE, ProgressionRules.xpRequiredForLevel(201));
        assertEquals(Integer.MAX_VALUE, ProgressionRules.xpRequiredForLevel(Integer.MAX_VALUE));
    }

    @Test(expected = IllegalArgumentException.class)
    public void negativeLevelsAreOutsideTheNonnegativeThresholdTable() {
        ProgressionRules.xpRequiredForLevel(-1);
    }

    @Test
    public void capacityFollowsTheDocumentedStepsAndClampsExtremeLevels() {
        int[] levels = { Integer.MIN_VALUE, -40, -1, 0, 4, 5, 9, 10, 15, 20, 25, 30, 34, 35, 200, Integer.MAX_VALUE };
        int[] capacities = { 6, 6, 6, 6, 6, 8, 8, 10, 12, 14, 16, 18, 18, 20, 20, 20 };
        for (int index = 0; index < levels.length; index++) {
            assertEquals(capacities[index], ProgressionRules.capacityForLevel(levels[index]));
        }
    }

    @Test
    public void pc002AppliesPositiveAndNegativeBoundaryChanges() {
        assertEquals(
            1,
            ProgressionRules.changeExperience(19, 1, false, 3, 4, 5)
                .getLevel());
        assertEquals(
            2,
            ProgressionRules.changeExperience(49, 1, false, 3, 4, 5)
                .getLevel());
        assertEquals(
            -2,
            ProgressionRules.changeExperience(-20, -1, false, 3, 4, 5)
                .getLevel());
    }

    @Test
    public void pc003DowngradeTruncatesHealthAndBothFoodStoresThenUpgradeDoesNotRefill() {
        ExperienceChange down = ProgressionRules.changeExperience(200, -1, false, 8.0f, 8, 8);
        assertEquals(200, down.getOldRawXp());
        assertEquals(199, down.getRawXp());
        assertEquals(5, down.getOldLevel());
        assertEquals(4, down.getLevel());
        assertEquals(8, down.getOldCapacity());
        assertEquals(6, down.getCapacity());
        assertEquals(6.0f, down.getHealth(), 0.0f);
        assertEquals(6, down.getSatiation());
        assertEquals(6, down.getNutrition());

        ExperienceChange up = ProgressionRules
            .changeExperience(199, 1, false, down.getHealth(), down.getSatiation(), down.getNutrition());
        assertEquals(5, up.getLevel());
        assertEquals(8, up.getCapacity());
        assertEquals(6.0f, up.getHealth(), 0.0f);
        assertEquals(6, up.getSatiation());
        assertEquals(6, up.getNutrition());
    }

    @Test
    public void upgradePreservesLowHealthAndSeparateFoodAmounts() {
        ExperienceChange result = ProgressionRules.changeExperience(199, 1, false, 3.25f, 2, 0);
        assertEquals(3.25f, result.getHealth(), 0.0f);
        assertEquals(2, result.getSatiation());
        assertEquals(0, result.getNutrition());
    }

    @Test
    public void downgradePreservesLowerValuesAndDoesNotAddAFoodLowerClamp() {
        ExperienceChange result = ProgressionRules.changeExperience(200, -1, false, 2.5f, -1, 4);
        assertEquals(2.5f, result.getHealth(), 0.0f);
        assertEquals(-1, result.getSatiation());
        assertEquals(4, result.getNutrition());
        assertEquals(
            0.0f,
            ProgressionRules.changeExperience(200, -1, false, -1, 0, 0)
                .getHealth(),
            0.0f);
    }

    @Test
    public void lowerXpBoundIsAppliedAfterAdditionIncludingExtremeNegativeInputs() {
        assertEquals(
            -800,
            ProgressionRules.changeExperience(-790, -30, false, 3, 4, 5)
                .getRawXp());
        assertEquals(
            -800,
            ProgressionRules.changeExperience(-800, Integer.MIN_VALUE, false, 3, 4, 5)
                .getRawXp());
        assertEquals(
            -800,
            ProgressionRules.changeExperience(Integer.MIN_VALUE, 0, false, 3, 4, 5)
                .getRawXp());
        assertEquals(
            -1,
            ProgressionRules.changeExperience(Integer.MIN_VALUE, Integer.MAX_VALUE, false, 3, 4, 5)
                .getRawXp());
    }

    @Test
    public void positiveIntBoundaryIsAllowedAndOverflowIsRejectedAsAProjectDecision() {
        assertEquals(
            Integer.MAX_VALUE,
            ProgressionRules.changeExperience(Integer.MAX_VALUE - 1, 1, false, 3, 4, 5)
                .getRawXp());
        try {
            ProgressionRules.changeExperience(Integer.MAX_VALUE, 1, false, 3, 4, 5);
            fail("Expected explicit overflow rejection");
        } catch (ArithmeticException expected) {
            assertEquals("Raw XP exceeds the signed int range", expected.getMessage());
        }
    }

    @Test
    public void sameLevelAndCreativeNegativeChangesDoNotRunTheDowngradeClamp() {
        ExperienceChange sameLevel = ProgressionRules.changeExperience(18, 1, false, 8, 8, 8);
        assertEquals(8.0f, sameLevel.getHealth(), 0.0f);
        assertEquals(8, sameLevel.getSatiation());
        ExperienceChange creative = ProgressionRules.changeExperience(0, -1, true, 8, 8, 8);
        assertEquals(0, creative.getLevel());
        assertEquals(8.0f, creative.getHealth(), 0.0f);
        assertEquals(8, creative.getNutrition());
    }

    @Test
    public void levelDecreaseClampsEvenWhenTheCapacityStepDoesNotChange() {
        ExperienceChange result = ProgressionRules.changeExperience(49, -30, false, 8.0f, 8, 8);
        assertEquals(1, result.getOldLevel());
        assertEquals(0, result.getLevel());
        assertEquals(6, result.getOldCapacity());
        assertEquals(6, result.getCapacity());
        assertEquals(6.0f, result.getHealth(), 0.0f);
        assertEquals(6, result.getSatiation());
        assertEquals(6, result.getNutrition());
    }

    @Test
    public void nonFiniteHealthIsRejectedAtTheRuleBoundary() {
        for (float health : new float[] { Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY }) {
            try {
                ProgressionRules.changeExperience(0, 1, false, health, 6, 6);
                fail("Expected rejection of non-finite health: " + health);
            } catch (IllegalArgumentException expected) {
                assertEquals("Health must be finite", expected.getMessage());
            }
        }
    }
}
