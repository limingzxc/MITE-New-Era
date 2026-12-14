package com.github.limingzxc.mitenewera.trade;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** G03-10 / ADV-014. The caller supplies the ID comparison and trading state. */
public class TradeResetTimerTest {

    @Test
    public void matchingLastOfferIdsSchedulesFortyTicksWithoutFiring() {
        TradeResetTimer timer = TradeResetTimer.IDLE.afterTrade(true);
        assertEquals(40, timer.getRemainingTicks());
        assertTrue(timer.needsInitialization());
        assertFalse(timer.isResetDue());
    }

    @Test
    public void otherOfferIdsLeaveAnIdleTimerIdle() {
        assertIdle(TradeResetTimer.IDLE.afterTrade(false));
    }

    @Test
    public void onlyTheFortiethNonTradingTickSignalsReset() {
        TradeResetTimer timer = advanceToLastTick(TradeResetTimer.IDLE.afterTrade(true)).tick(false);
        assertEquals(0, timer.getRemainingTicks());
        assertFalse(timer.needsInitialization());
        assertTrue(timer.isResetDue());
    }

    @Test
    public void tradingPausesTheCountdownEvenOneTickBeforeReset() {
        TradeResetTimer timer = TradeResetTimer.IDLE.afterTrade(true);
        for (int remaining = 40; remaining > 0; remaining--) {
            timer = timer.tick(true);
            assertEquals(remaining, timer.getRemainingTicks());
            assertTrue(timer.needsInitialization());
            assertFalse(timer.isResetDue());
            timer = timer.tick(false);
        }
        assertTrue(timer.isResetDue());
    }

    @Test
    public void idleAndExpiredTimersStaySilentOnFurtherTicks() {
        TradeResetTimer timer = advanceToLastTick(TradeResetTimer.IDLE.afterTrade(true)).tick(false);
        assertTrue(timer.isResetDue());
        for (boolean trading : new boolean[] { true, false }) {
            assertIdle(timer.tick(trading));
            assertIdle(TradeResetTimer.IDLE.tick(trading));
        }
    }

    @Test
    public void otherOfferIdsPreserveTheCountdownAndCannotRepeatTheSignal() {
        TradeResetTimer timer = advanceToLastTick(TradeResetTimer.IDLE.afterTrade(true)).afterTrade(false);
        assertEquals(1, timer.getRemainingTicks());
        assertTrue(timer.needsInitialization());
        assertFalse(timer.isResetDue());
        timer = timer.tick(false);
        assertTrue(timer.isResetDue());
        assertIdle(timer.afterTrade(false));
    }

    @Test
    public void anotherMatchRestartsTheFullDelayAndExpiryCanBeArmedAgain() {
        TradeResetTimer timer = advanceToLastTick(TradeResetTimer.IDLE.afterTrade(true));
        for (int cycle = 0; cycle < 2; cycle++) {
            timer = timer.afterTrade(true);
            assertEquals(40, timer.getRemainingTicks());
            assertTrue(timer.needsInitialization());
            assertFalse(timer.isResetDue());
            timer = advanceToLastTick(timer).tick(false);
            assertTrue(timer.isResetDue());
        }
        assertIdle(timer.tick(false));
    }

    private static TradeResetTimer advanceToLastTick(TradeResetTimer timer) {
        for (int tick = 1; tick < 40; tick++) {
            timer = timer.tick(false);
            assertTrue(timer.needsInitialization());
            assertFalse(timer.isResetDue());
        }
        assertEquals(1, timer.getRemainingTicks());
        return timer;
    }

    private static void assertIdle(TradeResetTimer timer) {
        assertEquals(0, timer.getRemainingTicks());
        assertFalse(timer.needsInitialization());
        assertFalse(timer.isResetDue());
    }
}
