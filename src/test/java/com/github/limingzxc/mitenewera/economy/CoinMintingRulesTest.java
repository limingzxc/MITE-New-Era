package com.github.limingzxc.mitenewera.economy;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

import com.github.limingzxc.mitenewera.economy.CoinMintingRules.Coin;
import com.github.limingzxc.mitenewera.economy.CoinMintingRules.Result;

public class CoinMintingRulesTest {

    @Test
    public void t1AllSixDenominationsRequireFullPaymentForTheWholeBatch() {
        assertEquals(6, Coin.values().length);
        checkCoin(Coin.COPPER, 5, 15);
        checkCoin(Coin.SILVER, 25, 75);
        checkCoin(Coin.GOLD, 100, 300);
        checkCoin(Coin.ANCIENT_METAL, 500, 1500);
        checkCoin(Coin.MITHRIL, 2500, 7500);
        checkCoin(Coin.ADAMANTIUM, 10000, 30000);
    }

    private static void checkCoin(Coin coin, int face, int batch) {
        assertEquals(face, coin.getFaceValue());
        check(CoinMintingRules.spend(coin, 1, face), true, face, face, 0);
        check(CoinMintingRules.spend(coin, 3, batch), true, batch, batch, 0);
        check(CoinMintingRules.spend(coin, 3, batch - 1), false, batch, 0, batch - 1);
        check(CoinMintingRules.spend(coin, 3, batch + 7), true, batch, batch, 7);
    }

    @Test
    public void t2MissingCoinAndNonPositiveCountsAreInvalid() {
        assertThrows(IllegalArgumentException.class, () -> CoinMintingRules.spend(null, 1, 100));
        for (int count : new int[] { 0, -1, Integer.MIN_VALUE }) {
            assertThrows(IllegalArgumentException.class, () -> CoinMintingRules.spend(Coin.GOLD, count, 100));
        }
    }

    @Test
    public void t2InsufficientSignedBalancesArePreserved() {
        for (int balance : new int[] { 0, -1, -800, Integer.MIN_VALUE }) {
            check(CoinMintingRules.spend(Coin.COPPER, 1, balance), false, 5, 0, balance);
        }
    }

    @Test
    public void t3LastAffordableBatchAndFirstCostBeyondIntRange() {
        int max = Integer.MAX_VALUE;
        check(CoinMintingRules.spend(Coin.ADAMANTIUM, 214748, max), true, 2147480000, 2147480000, 3647);
        check(CoinMintingRules.spend(Coin.ADAMANTIUM, 214749, max), false, 2147490000L, 0, max);
    }

    @Test
    public void t3CostCannotWrapToAFreeOrAffordableBatch() {
        check(CoinMintingRules.spend(Coin.ADAMANTIUM, 268435456, 0), false, 2684354560000L, 0, 0);
        check(CoinMintingRules.spend(Coin.COPPER, 858993460, 4), false, 4294967300L, 0, 4);
        int max = Integer.MAX_VALUE;
        check(CoinMintingRules.spend(Coin.ADAMANTIUM, max, max), false, 21474836470000L, 0, max);
    }

    private static void check(Result result, boolean affordable, long required, int spent, int balance) {
        assertEquals(affordable, result.isAffordable());
        assertEquals(required, result.getRequiredXp());
        assertEquals(spent, result.getSpentXp());
        assertEquals(balance, result.getRemainingXp());
    }
}
