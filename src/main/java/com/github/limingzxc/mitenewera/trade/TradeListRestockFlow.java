package com.github.limingzxc.mitenewera.trade;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** G03-20 / ADV-014. Carry one villager's timer and ordered offers together between server ticks. */
public final class TradeListRestockFlow {

    private final TradeResetTimer timer;
    private final List<TradeUses> offers;

    private TradeListRestockFlow(TradeResetTimer timer, List<TradeUses> offers) {
        this.timer = timer;
        this.offers = offers;
    }

    public static TradeListRestockFlow of(TradeResetTimer timer, List<TradeUses> offers) {
        Objects.requireNonNull(timer, "timer");
        List<TradeUses> snapshot = new ArrayList<>(offers);
        for (TradeUses offer : snapshot) Objects.requireNonNull(offer, "offer");
        return new TradeListRestockFlow(timer, Collections.unmodifiableList(snapshot));
    }

    public TradeListRestockFlow tick(boolean trading, TradeUses.RandomSource random) {
        boolean wasPending = timer.needsInitialization();
        TradeResetTimer nextTimer = timer.tick(trading);
        boolean due = nextTimer.isResetDue();
        if (!due) return new TradeListRestockFlow(nextTimer, offers);

        // Project convention: eligible offers draw consecutive pairs in the supplied list order.
        List<TradeUses> updated = new ArrayList<>(offers.size());
        for (TradeUses offer : offers) {
            updated.add(offer.restock(due, wasPending, offers.size(), random));
        }
        return new TradeListRestockFlow(nextTimer, Collections.unmodifiableList(updated));
    }

    public TradeResetTimer getTimer() {
        return timer;
    }

    public List<TradeUses> getOffers() {
        return offers;
    }
}
