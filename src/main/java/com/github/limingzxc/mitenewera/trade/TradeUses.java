package com.github.limingzxc.mitenewera.trade;

/** ADV-014 usage counters for a single offer. Each transition leaves the input unchanged. */
public final class TradeUses {

    private static final int DEFAULT_MAX_USES = 7;

    @FunctionalInterface
    public interface RandomSource {

        int nextInt(int bound);
    }

    private final int uses;
    private final int maxUses;

    private TradeUses(int uses, int maxUses) {
        if (uses < 0 || maxUses < 0) throw new IllegalArgumentException("Trade counts must be nonnegative");
        this.uses = uses;
        this.maxUses = maxUses;
    }

    public static TradeUses fresh() {
        return new TradeUses(0, DEFAULT_MAX_USES);
    }

    /** A null limit denotes the missing maxUses field. The caller must supply uses. */
    public static TradeUses restore(int uses, Integer maxUses) {
        return new TradeUses(uses, maxUses == null ? DEFAULT_MAX_USES : maxUses);
    }

    public int getUses() {
        return uses;
    }

    public int getMaxUses() {
        return maxUses;
    }

    public boolean isDisabled() {
        return uses >= maxUses;
    }

    public TradeUses tryUse() {
        return isDisabled() ? this : new TradeUses(uses + 1, maxUses);
    }

    /** Flags and the number of offers before any additions are supplied by the caller. */
    public TradeUses restock(boolean due, boolean needsInitialization, int offerCount, RandomSource random) {
        if (offerCount < 0) throw new IllegalArgumentException("Offer count must be nonnegative");
        if (!due || !needsInitialization || offerCount <= 1 || !isDisabled()) return this;
        if (random == null) throw new IllegalArgumentException("Restocking requires a random source");

        int increase = draw(random) + draw(random) + 2;
        return new TradeUses(uses, Math.addExact(maxUses, increase));
    }

    private static int draw(RandomSource random) {
        int value = random.nextInt(6);
        if (value < 0 || value >= 6) throw new IllegalArgumentException("Expected a draw in [0,6)");
        return value;
    }
}
