package com.github.limingzxc.mitenewera.trade;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

public class TradeUsesTest {

    @Test
    public void newOfferStartsUnusedWithSevenUsesAvailable() {
        assertOffer(TradeUses.fresh(), 0, 7, false);
    }

    @Test
    public void onlyAnAbsentLimitFallsBackToSevenAndUsesAreNeverClamped() {
        assertOffer(TradeUses.restore(8, null), 8, 7, true);
        assertOffer(TradeUses.restore(0, 0), 0, 0, true);
        assertOffer(TradeUses.restore(3, 3), 3, 3, true);
        assertOffer(TradeUses.restore(8, 11), 8, 11, false);
    }

    @Test
    public void eachUseAdvancesOnceUntilTheLimitAndDisabledOffersStayUnchanged() {
        TradeUses offer = TradeUses.fresh();
        for (int used = 0; used < 7; used++) {
            TradeUses next = offer.tryUse();
            assertOffer(offer, used, 7, false);
            offer = next;
        }
        assertOffer(offer, 7, 7, true);
        assertOffer(offer.tryUse(), 7, 7, true);
        assertOffer(
            TradeUses.restore(8, 7)
                .tryUse(),
            8,
            7,
            true);
        assertOffer(
            TradeUses.restore(2, 3)
                .tryUse(),
            3,
            3,
            true);
    }

    @Test
    public void restockRequiresBothFlagsMoreThanOneExistingOfferAndADisabledOffer() {
        TradeUses full = TradeUses.restore(7, 7);
        TradeUses available = TradeUses.restore(6, 7);
        Draws none = new Draws();
        assertOffer(full.restock(false, true, 2, none), 7, 7, true);
        assertOffer(full.restock(true, false, 2, none), 7, 7, true);
        assertOffer(full.restock(false, false, 2, none), 7, 7, true);
        assertOffer(full.restock(true, true, 0, none), 7, 7, true);
        assertOffer(full.restock(true, true, 1, none), 7, 7, true);
        assertOffer(available.restock(true, true, 2, none), 6, 7, false);
        Draws minimum = new Draws(0, 0);
        assertOffer(full.restock(true, true, 2, minimum), 7, 9, false);
        minimum.assertExhausted();
        assertOffer(full, 7, 7, true);
    }

    @Test
    public void invalidDrawIsRejectedBeforeRequestingAnotherValue() {
        TradeUses offer = TradeUses.restore(7, 7);
        for (int invalid : new int[] { -1, 6 }) {
            Draws badFirst = new Draws(invalid);
            assertThrows(IllegalArgumentException.class, () -> offer.restock(true, true, 2, badFirst));
            badFirst.assertExhausted();
            Draws badSecond = new Draws(4, invalid);
            assertThrows(IllegalArgumentException.class, () -> offer.restock(true, true, 2, badSecond));
            badSecond.assertExhausted();
        }
        assertOffer(offer, 7, 7, true);
    }

    @Test
    public void maximumRepresentableLimitSucceedsButOverflowCannotWrap() {
        int max = Integer.MAX_VALUE;
        TradeUses last = TradeUses.restore(max - 2, max - 2)
            .restock(true, true, 2, new Draws(0, 0));
        assertOffer(last, max - 2, max, false);
        assertOffer(
            last.tryUse()
                .tryUse()
                .tryUse(),
            max,
            max,
            true);
        TradeUses tooLarge = TradeUses.restore(max - 1, max - 1);
        Draws minimum = new Draws(0, 0);
        assertThrows(ArithmeticException.class, () -> tooLarge.restock(true, true, 2, minimum));
        minimum.assertExhausted();
        assertOffer(tooLarge, max - 1, max - 1, true);
    }

    @Test
    public void rejectsNegativeCountsBeforeAnyDraw() {
        assertThrows(IllegalArgumentException.class, () -> TradeUses.restore(-1, null));
        assertThrows(IllegalArgumentException.class, () -> TradeUses.restore(0, -1));
        TradeUses full = TradeUses.restore(7, 7);
        assertThrows(IllegalArgumentException.class, () -> full.restock(true, true, -1, new Draws()));
    }

    @Test
    public void onlyAnEligibleRestockNeedsARandomSource() {
        TradeUses offer = TradeUses.restore(7, 7);
        assertOffer(offer.restock(false, true, 2, null), 7, 7, true);
        assertThrows(IllegalArgumentException.class, () -> offer.restock(true, true, 2, null));
    }

    @Test
    public void allOrderedPairsGiveTheTriangularDistributionOnTopOfTheOldLimit() {
        TradeUses offer = TradeUses.restore(11, 11);
        int[] frequencies = new int[13];
        for (int first = 0; first < 6; first++) {
            for (int second = 0; second < 6; second++) {
                Draws pair = new Draws(first, second);
                TradeUses result = offer.restock(true, true, 3, pair);
                assertOffer(result, 11, 13 + first + second, false);
                frequencies[result.getMaxUses() - 11]++;
                pair.assertExhausted();
            }
        }
        assertArrayEquals(new int[] { 0, 0, 1, 2, 3, 4, 5, 6, 5, 4, 3, 2, 1 }, frequencies);
    }

    @Test
    public void onlyEligibleOffersConsumeConsecutivePairsFromTheSameSource() {
        Draws draws = new Draws(0, 1, 5, 3);
        TradeUses first = TradeUses.restore(7, 7)
            .restock(true, true, 3, draws);
        assertOffer(first, 7, 10, false);
        assertOffer(first.restock(true, true, 3, draws), 7, 10, false);
        assertOffer(
            TradeUses.restore(11, 11)
                .restock(true, true, 3, draws),
            11,
            21,
            false);
        draws.assertExhausted();
    }

    @Test
    public void restockingAnOverusedOfferCanLeaveItDisabledUntilTheLimitExceedsUses() {
        TradeUses over = TradeUses.restore(10, null);
        TradeUses stillOver = over.restock(true, true, 2, new Draws(0, 0));
        assertOffer(stillOver, 10, 9, true);
        assertOffer(over.restock(true, true, 2, new Draws(1, 0)), 10, 10, true);
        TradeUses open = stillOver.restock(true, true, 2, new Draws(0, 0));
        assertOffer(open, 10, 11, false);
        assertOffer(open.tryUse(), 11, 11, true);
    }

    private static void assertOffer(TradeUses offer, int uses, int maxUses, boolean disabled) {
        assertEquals(uses, offer.getUses());
        assertEquals(maxUses, offer.getMaxUses());
        assertEquals(disabled, offer.isDisabled());
    }

    private static final class Draws implements TradeUses.RandomSource {

        private final int[] values;
        private int index;

        private Draws(int... values) {
            this.values = values;
        }

        @Override
        public int nextInt(int bound) {
            assertEquals(6, bound);
            if (index == values.length) throw new AssertionError("Unexpected draw " + (index + 1));
            return values[index++];
        }

        private void assertExhausted() {
            assertEquals(values.length, index);
        }
    }
}
