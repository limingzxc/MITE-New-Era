package com.github.limingzxc.mitenewera.trade;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.util.function.IntUnaryOperator;

import org.junit.Test;

import com.github.limingzxc.mitenewera.trade.TradeQuantityRules.Direction;
import com.github.limingzxc.mitenewera.trade.TradeQuantityRules.Quote;

/** G03-04 / ADV-015. All trades are described from the villager's perspective. */
public class TradeQuantityRulesTest {

    @Test
    public void wheatPurchaseDrawsOnceFromFourQuantitiesAndPaysOneEmerald() {
        int[] quantities = { 18, 19, 20, 21 };
        for (int offset = 0; offset < quantities.length; offset++) {
            Draw draw = new Draw(4, offset);
            Quote quote = TradeQuantityRules.buyWheat(draw);
            assertEquals(1, draw.calls);
            assertEquals(Direction.VILLAGER_BUYS, quote.direction);
            assertEquals(quantities[offset], quote.items);
            assertEquals(1, quote.emeralds);
        }
    }

    @Test
    public void baseDrawExcludesUpperBoundForNegativeAndSingleValueRanges() {
        assertEquals(-5, TradeQuantityRules.drawBaseQuantity(-5, -2, new Draw(3, 0)));
        assertEquals(-3, TradeQuantityRules.drawBaseQuantity(-5, -2, new Draw(3, 2)));
        Draw only = new Draw(1, 0);
        assertEquals(7, TradeQuantityRules.drawBaseQuantity(7, 8, only));
        assertEquals(1, only.calls);
    }

    @Test
    public void positiveSaleChargesEmeraldsForOneItemRegardlessOfItemLimit() {
        Quote quote = TradeQuantityRules.sell(5, 1);
        assertEquals(Direction.VILLAGER_SELLS, quote.direction);
        assertEquals(5, quote.emeralds);
        assertEquals(1, quote.items);
    }

    @Test
    public void negativeSaleGivesMultipleItemsForOneEmerald() {
        Quote quote = TradeQuantityRules.sell(-3, 8);
        assertEquals(Direction.VILLAGER_SELLS, quote.direction);
        assertEquals(1, quote.emeralds);
        assertEquals(3, quote.items);
    }

    @Test
    public void negativeSaleStopsAtTheSuppliedStackLimit() {
        assertEquals(8, TradeQuantityRules.sell(-8, 8).items);
        Quote capped = TradeQuantityRules.sell(-9, 8);
        assertEquals(8, capped.items);
        assertEquals(1, capped.emeralds);
        assertEquals(1, TradeQuantityRules.sell(-5, 1).items);
    }

    @Test
    public void minimumIntegerStillProducesOneCappedStack() {
        Quote quote = TradeQuantityRules.sell(Integer.MIN_VALUE, 16);
        assertEquals(16, quote.items);
        assertEquals(1, quote.emeralds);
    }

    @Test
    public void zeroHasNoDefinedSalePrice() {
        assertThrows(IllegalArgumentException.class, () -> TradeQuantityRules.sell(0, 8));
    }

    @Test
    public void rejectsNonPositiveItemLimitsForEitherSign() {
        assertThrows(IllegalArgumentException.class, () -> TradeQuantityRules.sell(1, 0));
        assertThrows(IllegalArgumentException.class, () -> TradeQuantityRules.sell(-3, -1));
    }

    @Test
    public void rejectsEmptyReversedAndOversizedRangesBeforeDrawing() {
        IntUnaryOperator unexpected = bound -> {
            throw new AssertionError("Unexpected draw with bound " + bound);
        };
        assertThrows(IllegalArgumentException.class, () -> TradeQuantityRules.drawBaseQuantity(3, 3, unexpected));
        assertThrows(IllegalArgumentException.class, () -> TradeQuantityRules.drawBaseQuantity(5, 3, unexpected));
        assertThrows(
            IllegalArgumentException.class,
            () -> TradeQuantityRules.drawBaseQuantity(Integer.MIN_VALUE, 0, unexpected));
    }

    @Test
    public void rejectsOffsetsOutsideWheatRangeInsteadOfQuotingSeventeenOrTwentyTwo() {
        assertThrows(IllegalArgumentException.class, () -> TradeQuantityRules.buyWheat(bound -> -1));
        assertThrows(IllegalArgumentException.class, () -> TradeQuantityRules.buyWheat(bound -> bound));
    }

    private static final class Draw implements IntUnaryOperator {

        private final int expectedBound;
        private final int offset;
        private int calls;

        private Draw(int expectedBound, int offset) {
            this.expectedBound = expectedBound;
            this.offset = offset;
        }

        @Override
        public int applyAsInt(int bound) {
            assertEquals(expectedBound, bound);
            calls++;
            return offset;
        }
    }
}
