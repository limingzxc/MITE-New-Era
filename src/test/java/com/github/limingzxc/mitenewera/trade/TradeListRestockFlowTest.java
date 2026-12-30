package com.github.limingzxc.mitenewera.trade;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

/** G03-20 / ADV-014. One villager, one timer, one shared stream of draws. */
public class TradeListRestockFlowTest {

    @Test
    public void oneCountdownRestocksOnlyDisabledOffersInListOrderOnce() {
        Draws draws = new Draws(0, 0, 5, 5);
        List<TradeUses> offers = Arrays
            .asList(TradeUses.restore(10, 7), TradeUses.restore(6, 7), TradeUses.restore(7, 7));
        TradeListRestockFlow state = TradeListRestockFlow.of(TradeResetTimer.IDLE.afterTrade(true), offers);
        for (int remaining = 39; remaining > 0; remaining--) {
            state = state.tick(false, draws);
            assertTimer(state, remaining, true, false);
        }

        TradeListRestockFlow paused = state.tick(true, draws);
        assertTimer(paused, 1, true, false);
        assertEquals(offers, paused.getOffers());
        assertEquals(0, draws.count);

        TradeListRestockFlow expired = paused.tick(false, draws);
        assertTimer(expired, 0, false, true);
        assertRestocked(expired.getOffers());
        assertEquals(4, draws.count);
        assertEquals(offers, paused.getOffers());
        assertOffer(offers.get(0), 10, 7);
        assertOffer(offers.get(2), 7, 7);

        assertRestocked(expired.getOffers());
        assertTimer(expired, 0, false, true);
        TradeListRestockFlow next = expired.tick(false, draws);
        assertTimer(next, 0, false, false);
        assertRestocked(next.getOffers());
        assertEquals(4, draws.count);
    }

    @Test
    public void aSingleDisabledOfferConsumesExpiryWithoutDrawing() {
        Draws draws = new Draws();
        List<TradeUses> only = Collections.singletonList(TradeUses.restore(7, 7));
        TradeListRestockFlow expired = TradeListRestockFlow.of(lastTick(), only)
            .tick(false, draws);
        assertTimer(expired, 0, false, true);
        assertEquals(only, expired.getOffers());
        TradeListRestockFlow next = expired.tick(false, draws);
        assertTimer(next, 0, false, false);
        assertEquals(only, next.getOffers());
        assertEquals(0, draws.count);
    }

    @Test
    public void twoOffersQualifyEvenWhenOnlyOneIsDisabled() {
        Draws draws = new Draws(1, 4);
        List<TradeUses> offers = Arrays.asList(TradeUses.fresh(), TradeUses.restore(4, 4));
        TradeListRestockFlow state = TradeListRestockFlow.of(lastTick(), offers);
        offers.set(0, TradeUses.restore(7, 7));
        TradeListRestockFlow expired = state.tick(false, draws);
        assertTimer(expired, 0, false, true);
        assertEquals(
            2,
            expired.getOffers()
                .size());
        assertOffer(
            expired.getOffers()
                .get(0),
            0,
            7);
        assertOffer(
            expired.getOffers()
                .get(1),
            4,
            11);
        assertEquals(2, draws.count);
        assertThrows(
            UnsupportedOperationException.class,
            () -> expired.getOffers()
                .clear());
    }

    private static TradeResetTimer lastTick() {
        TradeResetTimer timer = TradeResetTimer.IDLE.afterTrade(true);
        for (int i = 0; i < 39; i++) timer = timer.tick(false);
        return timer;
    }

    private static void assertTimer(TradeListRestockFlow state, int ticks, boolean pending, boolean due) {
        assertEquals(
            ticks,
            state.getTimer()
                .getRemainingTicks());
        assertEquals(
            pending,
            state.getTimer()
                .needsInitialization());
        assertEquals(
            due,
            state.getTimer()
                .isResetDue());
    }

    private static void assertRestocked(List<TradeUses> offers) {
        assertEquals(3, offers.size());
        assertOffer(offers.get(0), 10, 9);
        assertTrue(
            offers.get(0)
                .isDisabled());
        assertOffer(offers.get(1), 6, 7);
        assertOffer(offers.get(2), 7, 19);
        assertFalse(
            offers.get(2)
                .isDisabled());
    }

    private static void assertOffer(TradeUses offer, int uses, int maxUses) {
        assertEquals(uses, offer.getUses());
        assertEquals(maxUses, offer.getMaxUses());
    }

    private static final class Draws implements TradeUses.RandomSource {

        private final int[] values;
        private int count;

        private Draws(int... values) {
            this.values = values;
        }

        @Override
        public int nextInt(int bound) {
            assertEquals(6, bound);
            assertTrue("Unexpected restock draw", count < values.length);
            return values[count++];
        }
    }
}
