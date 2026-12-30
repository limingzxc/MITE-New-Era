package com.github.limingzxc.mitenewera.trade;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** G03-17 / ADV-014. Observe the offer and timer returned by the same attempt. */
public class TradeUseFlowTest {

    @Test
    public void matchingUseAtTheLimitStillSchedulesAReset() {
        TradeUses offer = TradeUses.restore(6, 7);
        TradeUseFlow result = TradeUseFlow.tryUse(TradeResetTimer.IDLE, offer, true);

        assertTrue(result.wasUsed());
        assertOffer(result.getOffer(), 7, 7, true);
        assertTimer(result.getTimer(), 40, true);
        assertOffer(offer, 6, 7, false);
        assertTimer(TradeResetTimer.IDLE, 0, false);
    }

    @Test
    public void aDisabledOfferCannotStartOrRestartAReset() {
        TradeUseFlow last = TradeUseFlow.tryUse(TradeResetTimer.IDLE, TradeUses.restore(6, 7), true);
        TradeResetTimer pending = last.getTimer();
        pending = pending.tick(false);
        TradeUseFlow rejected = TradeUseFlow.tryUse(pending, last.getOffer(), true);
        assertFalse(rejected.wasUsed());
        assertOffer(rejected.getOffer(), 7, 7, true);
        assertTimer(rejected.getTimer(), 39, true);

        TradeUseFlow overused = TradeUseFlow.tryUse(TradeResetTimer.IDLE, TradeUses.restore(8, 7), true);
        assertFalse(overused.wasUsed());
        assertOffer(overused.getOffer(), 8, 7, true);
        assertTimer(overused.getTimer(), 0, false);
    }

    @Test
    public void observingANonMatchingUseTwiceDoesNotCountItTwice() {
        TradeUseFlow first = TradeUseFlow.tryUse(TradeResetTimer.IDLE, TradeUses.fresh(), false);
        for (int read = 0; read < 2; read++) {
            assertTrue(first.wasUsed());
            assertOffer(first.getOffer(), 1, 7, false);
            assertTimer(first.getTimer(), 0, false);
        }

        TradeUseFlow second = TradeUseFlow.tryUse(first.getTimer(), first.getOffer(), false);
        assertTrue(second.wasUsed());
        assertOffer(second.getOffer(), 2, 7, false);
        assertTimer(second.getTimer(), 0, false);
        assertOffer(first.getOffer(), 1, 7, false);
    }

    @Test
    public void aNonMatchingFinalUsePreservesTheLastPendingTick() {
        TradeResetTimer pending = oneTickLeft();
        TradeUseFlow result = TradeUseFlow.tryUse(pending, TradeUses.restore(2, 3), false);

        assertTrue(result.wasUsed());
        assertOffer(result.getOffer(), 3, 3, true);
        assertTimer(result.getTimer(), 1, true);
    }

    @Test
    public void aMatchingUseRestartsTheDelayWithoutAdvancingATick() {
        TradeResetTimer pending = oneTickLeft();
        TradeUseFlow result = TradeUseFlow.tryUse(pending, TradeUses.restore(7, 11), true);

        assertTrue(result.wasUsed());
        assertOffer(result.getOffer(), 8, 11, false);
        assertTimer(result.getTimer(), 40, true);
        assertTimer(pending, 1, true);
    }

    @Test
    public void aSuccessfulNonMatchDoesNotRepeatAnEarlierExpiry() {
        TradeResetTimer pending = oneTickLeft();
        TradeResetTimer expired = pending.tick(false);
        assertTrue(expired.isResetDue());

        TradeUseFlow result = TradeUseFlow.tryUse(expired, TradeUses.fresh(), false);
        assertTrue(result.wasUsed());
        assertOffer(result.getOffer(), 1, 7, false);
        assertTimer(result.getTimer(), 0, false);
        assertTrue(expired.isResetDue());
    }

    @Test
    public void aRejectedNonMatchLeavesTheInputTimerUntouched() {
        TradeResetTimer pending = oneTickLeft();
        TradeResetTimer expired = pending.tick(false);
        TradeUseFlow rejected = TradeUseFlow.tryUse(expired, TradeUses.restore(3, 3), false);

        assertFalse(rejected.wasUsed());
        assertOffer(rejected.getOffer(), 3, 3, true);
        TradeResetTimer unchanged = rejected.getTimer();
        assertEquals(0, unchanged.getRemainingTicks());
        assertFalse(unchanged.needsInitialization());
        assertTrue(unchanged.isResetDue());
    }

    private static TradeResetTimer oneTickLeft() {
        TradeResetTimer timer = TradeResetTimer.IDLE.afterTrade(true);
        for (int tick = 0; tick < 39; tick++) {
            timer = timer.tick(false);
        }
        assertTimer(timer, 1, true);
        return timer;
    }

    private static void assertOffer(TradeUses offer, int uses, int maxUses, boolean disabled) {
        assertEquals(uses, offer.getUses());
        assertEquals(maxUses, offer.getMaxUses());
        assertEquals(disabled, offer.isDisabled());
    }

    private static void assertTimer(TradeResetTimer timer, int remaining, boolean pending) {
        assertEquals(remaining, timer.getRemainingTicks());
        assertEquals(pending, timer.needsInitialization());
        assertFalse(timer.isResetDue());
    }
}
