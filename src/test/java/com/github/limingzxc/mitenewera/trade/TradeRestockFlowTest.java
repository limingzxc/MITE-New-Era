package com.github.limingzxc.mitenewera.trade;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** G03-14 / ADV-014. Carry both results through the same single-offer tick. */
public class TradeRestockFlowTest {

    @Test
    public void tradingPausesTheLastTickThenExpiryRestocksExactlyOnce() {
        ZeroDraws draws = new ZeroDraws();
        TradeRestockFlow state = advanceToLastTick(TradeUses.restore(7, 7), 2, draws);

        TradeRestockFlow paused = state.tick(true, 2, draws);
        assertPending(paused.getTimer(), 1);
        assertOffer(paused.getOffer(), 7, 7);
        assertEquals(0, draws.count);

        TradeRestockFlow expired = paused.tick(false, 2, draws);
        assertExpired(expired.getTimer());
        assertOffer(expired.getOffer(), 7, 9);
        assertEquals(2, draws.count);
        assertPending(paused.getTimer(), 1);
        assertOffer(paused.getOffer(), 7, 7);

        TradeRestockFlow next = expired.tick(false, 2, draws);
        assertIdle(next.getTimer());
        assertOffer(next.getOffer(), 7, 9);
        assertEquals(2, draws.count);
    }

    @Test
    public void aSingleOfferConsumesExpiryWithoutDrawingOrDeferringRestock() {
        ZeroDraws draws = new ZeroDraws();
        TradeRestockFlow state = advanceToLastTick(TradeUses.restore(7, 7), 1, draws);
        TradeRestockFlow expired = state.tick(false, 1, draws);
        assertExpired(expired.getTimer());
        assertOffer(expired.getOffer(), 7, 7);

        TradeRestockFlow next = expired.tick(false, 2, draws);
        assertIdle(next.getTimer());
        assertOffer(next.getOffer(), 7, 7);
        assertEquals(0, draws.count);
    }

    @Test
    public void anOfferStillDisabledAfterRestockDoesNotDrawAgainOnTheNextTick() {
        ZeroDraws draws = new ZeroDraws();
        TradeRestockFlow state = advanceToLastTick(TradeUses.restore(10, 7), 2, draws);
        TradeRestockFlow expired = state.tick(false, 2, draws);
        assertExpired(expired.getTimer());
        assertOffer(expired.getOffer(), 10, 9);
        assertEquals(2, draws.count);

        TradeRestockFlow next = expired.tick(false, 2, draws);
        assertIdle(next.getTimer());
        assertOffer(next.getOffer(), 10, 9);
        assertEquals(2, draws.count);
    }

    private static TradeRestockFlow advanceToLastTick(TradeUses offer, int offerCount, ZeroDraws draws) {
        TradeRestockFlow state = new TradeRestockFlow(TradeResetTimer.IDLE.afterTrade(true), offer);
        for (int remaining = 39; remaining > 0; remaining--) {
            state = state.tick(false, offerCount, draws);
            assertPending(state.getTimer(), remaining);
        }
        assertEquals(0, draws.count);
        return state;
    }

    private static void assertPending(TradeResetTimer timer, int remaining) {
        assertEquals(remaining, timer.getRemainingTicks());
        assertTrue(timer.needsInitialization());
        assertFalse(timer.isResetDue());
    }

    private static void assertExpired(TradeResetTimer timer) {
        assertEquals(0, timer.getRemainingTicks());
        assertFalse(timer.needsInitialization());
        assertTrue(timer.isResetDue());
    }

    private static void assertIdle(TradeResetTimer timer) {
        assertEquals(0, timer.getRemainingTicks());
        assertFalse(timer.needsInitialization());
        assertFalse(timer.isResetDue());
    }

    private static void assertOffer(TradeUses offer, int uses, int maxUses) {
        assertEquals(uses, offer.getUses());
        assertEquals(maxUses, offer.getMaxUses());
    }

    private static final class ZeroDraws implements TradeUses.RandomSource {

        private int count;

        @Override
        public int nextInt(int bound) {
            assertEquals(6, bound);
            count++;
            return 0;
        }
    }
}
