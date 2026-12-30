package com.github.limingzxc.mitenewera.trade;

/** G03-10 / ADV-014. Carry the returned timer forward after each completed trade or tick. */
public final class TradeResetTimer {

    public static final TradeResetTimer IDLE = new TradeResetTimer(0, false);
    private static final TradeResetTimer SCHEDULED = new TradeResetTimer(40, false);

    private final int remainingTicks;
    private final boolean resetDue;

    private TradeResetTimer(int remainingTicks, boolean resetDue) {
        this.remainingTicks = remainingTicks;
        this.resetDue = resetDue;
    }

    public TradeResetTimer afterTrade(boolean matchesLastOfferIds) {
        if (matchesLastOfferIds) return SCHEDULED;
        return needsInitialization() ? this : IDLE;
    }

    public TradeResetTimer tick(boolean trading) {
        if (!needsInitialization()) return IDLE;
        if (trading) return this;
        return new TradeResetTimer(remainingTicks - 1, remainingTicks == 1);
    }

    public int getRemainingTicks() {
        return remainingTicks;
    }

    public boolean needsInitialization() {
        return remainingTicks > 0;
    }

    /** True only on the step that consumes the last non-trading tick. */
    public boolean isResetDue() {
        return resetDue;
    }
}
