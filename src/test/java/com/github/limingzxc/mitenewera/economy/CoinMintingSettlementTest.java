package com.github.limingzxc.mitenewera.economy;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

import org.junit.Test;
import org.junit.runner.JUnitCore;

import com.github.limingzxc.mitenewera.economy.CoinMintingRules.Coin;
import com.github.limingzxc.mitenewera.player.progression.ProgressionRules.ExperienceChange;

public class CoinMintingSettlementTest {

    public static void main(String[] args) {
        JUnitCore.main(CoinMintingSettlementTest.class.getName());
    }

    @Test
    public void t1WholeBatchCrossesLevelsAndTruncatesAllThreeStoresOnce() {
        CoinMintingSettlement settlement = CoinMintingSettlement.settle(Coin.GOLD, 5, 650, 10, 10, 10)
            .get();
        assertEquals(500, settlement.getSpentXp());
        ExperienceChange change = settlement.getExperienceChange();
        assertEquals(650, change.getOldRawXp());
        assertEquals(150, change.getRawXp());
        assertEquals(10, change.getOldLevel());
        assertEquals(4, change.getLevel());
        assertEquals(10, change.getOldCapacity());
        assertEquals(6, change.getCapacity());
        assertEquals(6.0f, change.getHealth(), 0.0f);
        assertEquals(6, change.getSatiation());
        assertEquals(6, change.getNutrition());
    }

    @Test
    public void t2ExactPaymentLeavesZeroAndPreservesLowerValues() {
        CoinMintingSettlement settlement = CoinMintingSettlement.settle(Coin.SILVER, 3, 75, 3.25f, 2, 5)
            .get();
        assertEquals(75, settlement.getSpentXp());
        ExperienceChange change = settlement.getExperienceChange();
        assertEquals(75, change.getOldRawXp());
        assertEquals(0, change.getRawXp());
        assertEquals(2, change.getOldLevel());
        assertEquals(0, change.getLevel());
        assertEquals(3.25f, change.getHealth(), 0.0f);
        assertEquals(2, change.getSatiation());
        assertEquals(5, change.getNutrition());
    }

    @Test
    public void t3OneShortRejectsTheEntireBatchBeforeProgression() {
        assertRejected(Coin.SILVER, 3, 74);
        // A call to changeExperience, even with zero delta, would reject NaN.
        assertFalse(
            CoinMintingSettlement.settle(Coin.SILVER, 3, 74, Float.NaN, 2, 5)
                .isPresent());
    }

    @Test
    public void t4NegativeBalancesPublishNoChangeEvenBelowTheXpFloor() {
        for (int rawXp : new int[] { -1, -800, -801, Integer.MIN_VALUE }) {
            assertRejected(Coin.COPPER, 1, rawXp);
        }
    }

    @Test
    public void t5OnlyAffordableProductsCanBecomeSignedExperienceDeltas() {
        CoinMintingSettlement settlement = CoinMintingSettlement
            .settle(Coin.ADAMANTIUM, 214748, Integer.MAX_VALUE, 20, 20, 20)
            .get();
        assertEquals(2147480000, settlement.getSpentXp());
        assertEquals(
            3647,
            settlement.getExperienceChange()
                .getRawXp());
        assertRejected(Coin.ADAMANTIUM, 214749, Integer.MAX_VALUE);
        assertRejected(Coin.COPPER, 858993460, 4);
    }

    private static void assertRejected(Coin coin, int count, int rawXp) {
        assertFalse(
            CoinMintingSettlement.settle(coin, count, rawXp, 6, 6, 6)
                .isPresent());
    }

    @Test
    public void t6MissingCoinAndNonPositiveQuantitiesAreInvalid() {
        assertThrows(IllegalArgumentException.class, () -> CoinMintingSettlement.settle(null, 1, 100, 6, 6, 6));
        for (int count : new int[] { 0, -1, Integer.MIN_VALUE }) {
            assertThrows(
                IllegalArgumentException.class,
                () -> CoinMintingSettlement.settle(Coin.GOLD, count, 100, 6, 6, 6));
        }
    }

    @Test
    public void t7InvalidHealthCannotProduceAPartialSettlement() {
        for (float health : new float[] { Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY }) {
            assertThrows(
                IllegalArgumentException.class,
                () -> CoinMintingSettlement.settle(Coin.GOLD, 1, 100, health, 6, 6));
        }
    }

    @Test
    public void t8RepeatedQueriesReturnTheOriginalProjectionWithoutAnotherDebit() {
        CoinMintingSettlement settlement = CoinMintingSettlement.settle(Coin.SILVER, 1, 225, 7.5f, 4, 8)
            .get();
        ExperienceChange first = settlement.getExperienceChange();
        for (int i = 0; i < 3; i++) {
            assertEquals(25, settlement.getSpentXp());
            ExperienceChange change = settlement.getExperienceChange();
            assertSame(first, change);
            assertEquals(225, change.getOldRawXp());
            assertEquals(200, change.getRawXp());
            assertEquals(5, change.getOldLevel());
            assertEquals(5, change.getLevel());
            assertEquals(7.5f, change.getHealth(), 0.0f);
            assertEquals(4, change.getSatiation());
            assertEquals(8, change.getNutrition());
        }
    }
}
