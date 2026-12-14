package com.github.limingzxc.mitenewera.item.enchant;

/** ADV-003 payment requests only. The caller supplies the quote and the resolved item or roll branch. */
public final class EnchantPaymentRules {

    public enum Outcome {
        INSUFFICIENT_RAW_XP,
        NO_ENCHANTMENTS,
        ENCHANT_ITEM,
        EXPERIENCE_BOTTLE,
        ENCHANTED_GOLDEN_APPLE
    }

    public enum Branch {

        ORDINARY_EMPTY(Outcome.NO_ENCHANTMENTS),
        ORDINARY_NONEMPTY(Outcome.ENCHANT_ITEM),
        WATER_BOTTLE(Outcome.EXPERIENCE_BOTTLE),
        NORMAL_GOLDEN_APPLE(Outcome.ENCHANTED_GOLDEN_APPLE);

        private final Outcome outcomeIfAffordable;

        Branch(Outcome outcomeIfAffordable) {
            this.outcomeIfAffordable = outcomeIfAffordable;
        }
    }

    private EnchantPaymentRules() {}

    /** Creative bypasses only the balance check. A successful decision still requests the full debit. */
    public static Decision decide(int quote, int rawXp, boolean creative, Branch branch) {
        if (quote <= 0) throw new IllegalArgumentException("A positive quote is required");
        if (branch == null) throw new IllegalArgumentException("A resolved branch is required");
        int cost = Math.multiplyExact(quote, 100);
        if (!creative && rawXp < cost) return new Decision(cost, Outcome.INSUFFICIENT_RAW_XP);
        return new Decision(cost, branch.outcomeIfAffordable);
    }

    public static final class Decision {

        private final int rawXpCost;
        private final Outcome outcome;

        private Decision(int rawXpCost, Outcome outcome) {
            this.rawXpCost = rawXpCost;
            this.outcome = outcome;
        }

        public int getRawXpCost() {
            return rawXpCost;
        }

        public Outcome getOutcome() {
            return outcome;
        }

        /** Zero means no request. Applying a delta and any balance limits belong to the XP owner. */
        public int getRequestedRawXpDelta() {
            return outcome == Outcome.INSUFFICIENT_RAW_XP || outcome == Outcome.NO_ENCHANTMENTS ? 0 : -rawXpCost;
        }
    }
}
