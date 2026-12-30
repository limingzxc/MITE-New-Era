package com.github.limingzxc.mitenewera.trade;

import java.util.Objects;

/** G03-14 / ADV-014. The caller carries the returned timer and single offer together into the next tick. */
public final class TradeRestockFlow {

    private final TradeResetTimer timer;
    private final TradeUses offer;

    public TradeRestockFlow(TradeResetTimer timer, TradeUses offer) {
        this.timer = Objects.requireNonNull(timer, "timer");
        this.offer = Objects.requireNonNull(offer, "offer");
    }

    /** Advance once per tick, using the number of offers before any additions. */
    public TradeRestockFlow tick(boolean trading, int offerCount, TradeUses.RandomSource random) {
        // Expiry clears the pending flag on the same tick that emits the reset signal.
        boolean wasPending = timer.needsInitialization();
        TradeResetTimer nextTimer = timer.tick(trading);
        TradeUses nextOffer = offer.restock(nextTimer.isResetDue(), wasPending, offerCount, random);
        return new TradeRestockFlow(nextTimer, nextOffer);
    }

    public TradeResetTimer getTimer() {
        return timer;
    }

    public TradeUses getOffer() {
        return offer;
    }
}
