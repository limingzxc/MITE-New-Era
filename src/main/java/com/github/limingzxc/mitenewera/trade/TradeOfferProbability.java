package com.github.limingzxc.mitenewera.trade;

/** G03-25 / ADV-013. One candidate evaluated against a caller-supplied sample. */
public final class TradeOfferProbability {

    private static final double PIVOT = 0.9;

    public final double bonus;
    public final double threshold;
    public final boolean hit;

    private TradeOfferProbability(double bonus, double threshold, double sample) {
        this.bonus = bonus;
        this.threshold = threshold;
        this.hit = sample < threshold;
    }

    /** Double precision and input bounds are provisional project choices. */
    public static TradeOfferProbability evaluate(int existingOffers, double baseProbability, double sample) {
        if (existingOffers < 0) throw new IllegalArgumentException("Offer count must be nonnegative");
        if (!(baseProbability >= 0.0 && baseProbability <= 1.0)) {
            throw new IllegalArgumentException("Base probability must be in [0, 1]");
        }
        if (!(sample >= 0.0 && sample < 1.0)) throw new IllegalArgumentException("Sample must be in [0, 1)");

        double bonus = Math.sqrt(existingOffers) * 0.2;
        double sum = baseProbability + bonus;
        // Reflect once, preserving even a negative threshold.
        double threshold = sum > PIVOT ? PIVOT - (sum - PIVOT) : sum;
        return new TradeOfferProbability(bonus, threshold, sample);
    }
}
