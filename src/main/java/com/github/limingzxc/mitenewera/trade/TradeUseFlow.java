package com.github.limingzxc.mitenewera.trade;

import java.util.Objects;

/** G03-17 / ADV-014. Immutable result of one attempt to use a single offer. */
public final class TradeUseFlow {

    private final TradeResetTimer timer;
    private final TradeUses offer;
    private final boolean used;

    private TradeUseFlow(TradeResetTimer timer, TradeUses offer, boolean used) {
        this.timer = timer;
        this.offer = offer;
        this.used = used;
    }

    /** The caller supplies the item ID comparison and carries both returned states forward. */
    public static TradeUseFlow tryUse(TradeResetTimer timer, TradeUses offer, boolean matchesLastOfferIds) {
        Objects.requireNonNull(timer, "timer");
        if (offer.isDisabled()) return new TradeUseFlow(timer, offer, false);

        TradeUses nextOffer = offer.tryUse();
        return new TradeUseFlow(timer.afterTrade(matchesLastOfferIds), nextOffer, true);
    }

    public boolean wasUsed() {
        return used;
    }

    public TradeResetTimer getTimer() {
        return timer;
    }

    public TradeUses getOffer() {
        return offer;
    }
}
