package com.github.limingzxc.mitenewera.trade;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import com.github.limingzxc.mitenewera.trade.TradeListRestockFlow.UseResult;

/** G03-23 / ADV-014. Each use and each tick is a separate call on the last returned snapshot. */
public class TradeListUseTest {

    @Test
    public void matchingFinalUseOnlyChangesTheSelectedPosition() {
        TradeUses shared = TradeUses.restore(6, 7);
        TradeListRestockFlow before = idle(shared, shared, TradeUses.restore(2, 5));
        UseResult result = before.tryUse(1, true);

        assertTrue(result.wasUsed());
        TradeListRestockFlow after = result.getState();
        List<TradeUses> offers = after.getOffers();
        assertEquals(3, offers.size());
        assertOffer(offers.get(0), 6, 7);
        assertOffer(offers.get(1), 7, 7);
        assertTrue(
            offers.get(1)
                .isDisabled());
        assertOffer(offers.get(2), 2, 5);
        assertTimer(after, 40, false);
        assertThrows(UnsupportedOperationException.class, () -> offers.set(1, shared));
        assertOffer(
            before.getOffers()
                .get(1),
            6,
            7);
        assertTimer(before, 0, false);
    }

    @Test
    public void retryingADisabledOfferCannotRestartTheSharedTimer() {
        TradeListRestockFlow start = idle(TradeUses.fresh(), TradeUses.restore(6, 7));
        UseResult last = start.tryUse(1, true);
        assertTrue(last.wasUsed());
        TradeListRestockFlow pending = last.getState()
            .tick(false, null);
        for (int attempt = 0; attempt < 2; attempt++) {
            UseResult retry = pending.tryUse(1, true);
            assertFalse(retry.wasUsed());
            pending = retry.getState();
            assertTimer(pending, 39, false);
            assertOffer(
                pending.getOffers()
                    .get(0),
                0,
                7);
            assertOffer(
                pending.getOffers()
                    .get(1),
                7,
                7);
        }
    }

    @Test
    public void nonMatchesKeepIdleOrPendingTimeAndAMatchRestartsIt() {
        TradeListRestockFlow start = idle(TradeUses.restore(1, 3), TradeUses.fresh());
        UseResult first = start.tryUse(0, false);
        assertTrue(first.wasUsed());
        assertTimer(first.getState(), 0, false);
        assertOffer(
            first.getState()
                .getOffers()
                .get(0),
            2,
            3);

        UseResult match = first.getState()
            .tryUse(1, true);
        assertTrue(match.wasUsed());
        TradeListRestockFlow pending = match.getState()
            .tick(false, null);
        UseResult second = pending.tryUse(0, false);
        assertTrue(second.wasUsed());
        TradeListRestockFlow retained = second.getState();
        assertTimer(retained, 39, false);
        assertOffer(
            retained.getOffers()
                .get(0),
            3,
            3);
        assertOffer(
            retained.getOffers()
                .get(1),
            1,
            7);

        UseResult restart = retained.tryUse(1, true);
        assertTrue(restart.wasUsed());
        assertTimer(restart.getState(), 40, false);
        assertOffer(
            restart.getState()
                .getOffers()
                .get(1),
            2,
            7);
        assertTimer(retained, 39, false);
    }

    @Test
    public void fortiethIdleTickAfterTradeRestocksTheListOnlyOnce() {
        TradeListRestockFlow start = idle(TradeUses.restore(10, 7), TradeUses.restore(6, 7), TradeUses.fresh());
        UseResult sale = start.tryUse(1, true);
        assertTrue(sale.wasUsed());
        TradeListRestockFlow state = sale.getState();
        Draws draws = new Draws();
        for (int remaining = 39; remaining > 0; remaining--) {
            state = state.tick(false, draws);
            assertTimer(state, remaining, false);
        }
        TradeListRestockFlow paused = state.tick(true, draws);
        assertTimer(paused, 1, false);
        assertEquals(0, draws.count);

        TradeListRestockFlow expired = paused.tick(false, draws);
        assertTimer(expired, 0, true);
        List<TradeUses> offers = expired.getOffers();
        assertEquals(3, offers.size());
        assertOffer(offers.get(0), 10, 9);
        assertOffer(offers.get(1), 7, 19);
        assertOffer(offers.get(2), 0, 7);
        assertEquals(4, draws.count);
        TradeListRestockFlow next = expired.tick(false, draws);
        assertTimer(next, 0, false);
        assertEquals(offers, next.getOffers());
        assertEquals(4, draws.count);
        assertOffer(
            paused.getOffers()
                .get(1),
            7,
            7);
        assertTimer(sale.getState(), 40, false);
        assertOffer(
            start.getOffers()
                .get(1),
            6,
            7);
    }

    private static TradeListRestockFlow idle(TradeUses... offers) {
        return TradeListRestockFlow.of(TradeResetTimer.IDLE, Arrays.asList(offers));
    }

    private static void assertOffer(TradeUses offer, int uses, int limit) {
        assertEquals(uses, offer.getUses());
        assertEquals(limit, offer.getMaxUses());
    }

    private static void assertTimer(TradeListRestockFlow state, int remaining, boolean due) {
        TradeResetTimer timer = state.getTimer();
        assertEquals(remaining, timer.getRemainingTicks());
        assertEquals(remaining > 0, timer.needsInitialization());
        assertEquals(due, timer.isResetDue());
    }

    private static final class Draws implements TradeUses.RandomSource {

        private final int[] values = { 0, 0, 5, 5 };
        private int count;

        @Override
        public int nextInt(int bound) {
            assertEquals(6, bound);
            assertTrue("Unexpected restock draw", count < values.length);
            return values[count++];
        }
    }
}
