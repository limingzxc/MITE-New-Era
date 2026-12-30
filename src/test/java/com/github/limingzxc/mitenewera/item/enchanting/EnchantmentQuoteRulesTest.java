package com.github.limingzxc.mitenewera.item.enchanting;

import static com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.ItemKind.REGULAR;
import static com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.ItemKind.UNENCHANTED_GOLDEN_APPLE;
import static com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.ItemKind.WATER_BOTTLE;
import static com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.TableType.EMERALD;
import static com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.TableType.OTHER;
import static com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.quote;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

import com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.Quotes;

/** G02-01 / ADV-002. All offsets and item facts are explicit. */
public class EnchantmentQuoteRulesTest {

    private static final double UPPER_PREDECESSOR = Math.nextDown(0.1);

    @Test
    public void noBookshelvesStillGiveOneUnitOfTablePower() {
        assertQuotes(1, 1, 2, quote(0, EMERALD, REGULAR, 100, 0, 0));
        assertQuotes(1, 3, 4, quote(0, OTHER, REGULAR, 100, 0, 0));
    }

    @Test
    public void bothTablesCapBookshelvesBeforeAddingOne() {
        assertQuotes(16, 32, 48, quote(23, EMERALD, REGULAR, 100, 0, 0));
        assertQuotes(32, 64, 96, quote(23, OTHER, REGULAR, 100, 0, 0));
        for (int shelves : new int[] { 24, 25, Integer.MAX_VALUE }) {
            assertQuotes(17, 33, 50, quote(shelves, EMERALD, REGULAR, 100, 0, 0));
            assertQuotes(33, 67, 100, quote(shelves, OTHER, REGULAR, Integer.MAX_VALUE, 0, 0));
        }
    }

    @Test
    public void powerCrossesFullHalfAndQuarterBandsThenStops() {
        int[] powers = { 6, 8, 10, 14, 16, 18, 22, 24, 26 };
        int[] expected = { 6, 8, 9, 11, 12, 13, 14, 14, 14 };
        for (int i = 0; i < powers.length; i++) {
            Quotes quotes = quote(powers[i] / 2 - 1, EMERALD, REGULAR, 8, 0, 0);
            assertEquals("P=" + powers[i], expected[i], quotes.getThird());
        }
        assertQuotes(5, 9, 14, quote(24, OTHER, REGULAR, 8, 0, 0));
    }

    @Test
    public void roundsCombinedPowerOnceBeforePricingTheLowerTiers() {
        // 5 + 3/2 = 6.5 -> 7. Applying the ratio to 6.5 would give 4 in the second tier.
        assertQuotes(2, 5, 7, quote(1, OTHER, REGULAR, 5, 0, 0));
        // 5 + 5/2 + 2/4 = 8. Rounding the two bands separately would give 9.
        assertQuotes(3, 5, 8, quote(2, OTHER, REGULAR, 5, 0, 0));
    }

    @Test
    public void saturatedQuarterBandRoundsDownAtOneQuarterAndUpAtHalfOrMore() {
        assertQuotes(2, 3, 5, quote(24, OTHER, REGULAR, 3, 0, 0));
        assertQuotes(4, 7, 11, quote(24, OTHER, REGULAR, 6, 0, 0));
        assertQuotes(5, 11, 16, quote(24, OTHER, REGULAR, 9, 0, 0));
    }

    @Test
    public void nonpositiveEnchantabilityBypassesTheMinimumQuote() {
        for (int value : new int[] { 0, -1, Integer.MIN_VALUE }) {
            assertQuotes(0, 0, 0, quote(24, OTHER, REGULAR, value, UPPER_PREDECESSOR, -0.1));
        }
    }

    @Test
    public void positiveLowPowerNeverOffersZero() {
        assertQuotes(1, 1, 2, quote(0, EMERALD, REGULAR, 1, -0.1, 0));
    }

    @Test
    public void waterBottleAndUnenchantedGoldenAppleAlwaysOfferTwo() {
        assertQuotes(2, 2, 2, quote(0, EMERALD, WATER_BOTTLE, 0, -0.1, 0));
        assertQuotes(2, 2, 2, quote(24, OTHER, WATER_BOTTLE, 100, 0, UPPER_PREDECESSOR));
        assertQuotes(2, 2, 2, quote(0, EMERALD, UNENCHANTED_GOLDEN_APPLE, -1, 0, -0.1));
        assertQuotes(2, 2, 2, quote(24, OTHER, UNENCHANTED_GOLDEN_APPLE, 100, UPPER_PREDECESSOR, 0));
    }

    @Test
    public void offsetsChangeIndependentRatiosAndLeaveThirdTierAlone() {
        assertQuotes(23, 77, 100, quote(24, OTHER, REGULAR, 100, -0.1, UPPER_PREDECESSOR));
        assertQuotes(43, 57, 100, quote(24, OTHER, REGULAR, 100, UPPER_PREDECESSOR, -0.1));
    }

    @Test
    public void exactLowerBoundRoundsHalfUpButUpperPredecessorStaysBelowHalf() {
        // Power 15 gives bases 5 and 10. The lower shift is -1.5, the upper is strictly below +1.5.
        assertQuotes(4, 9, 15, quote(4, OTHER, REGULAR, 10, -0.1, -0.1));
        assertQuotes(6, 11, 15, quote(4, OTHER, REGULAR, 10, UPPER_PREDECESSOR, UPPER_PREDECESSOR));
    }

    @Test
    public void rejectsEachInvalidOffsetIndependently() {
        double[] invalid = { Math.nextDown(-0.1), 0.1, Double.NaN, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY };
        for (double offset : invalid) {
            assertThrows(IllegalArgumentException.class, () -> quote(0, EMERALD, REGULAR, 1, offset, 0));
            assertThrows(IllegalArgumentException.class, () -> quote(0, EMERALD, REGULAR, 1, 0, offset));
        }
    }

    @Test
    public void rejectsNegativeCountsAndMissingCategories() {
        assertThrows(IllegalArgumentException.class, () -> quote(-1, OTHER, REGULAR, 1, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> quote(0, null, REGULAR, 1, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> quote(0, OTHER, null, 1, 0, 0));
    }

    private static void assertQuotes(int first, int second, int third, Quotes actual) {
        assertEquals("first", first, actual.getFirst());
        assertEquals("second", second, actual.getSecond());
        assertEquals("third", third, actual.getThird());
    }
}
