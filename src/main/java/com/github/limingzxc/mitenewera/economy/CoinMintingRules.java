package com.github.limingzxc.mitenewera.economy;

/** ECON-001. Computes one whole minting batch in raw XP without changing player state. */
public final class CoinMintingRules {

    private CoinMintingRules() {}

    public enum Coin {

        COPPER(5),
        SILVER(25),
        GOLD(100),
        ANCIENT_METAL(500),
        MITHRIL(2500),
        ADAMANTIUM(10000);

        private final int faceValue;

        Coin(int faceValue) {
            this.faceValue = faceValue;
        }

        public int getFaceValue() {
            return faceValue;
        }
    }

    /** Project input policy: positive int quantities, signed balances, no inventory limits. */
    public static Result spend(Coin coin, int quantity, int rawXp) {
        if (coin == null || quantity <= 0) throw new IllegalArgumentException("Expected a coin and positive quantity");
        long required = (long) coin.faceValue * quantity;
        // Only an affordable cost is narrowed, so both the debit and balance fit in an int.
        int spent = required <= rawXp ? (int) required : 0;
        return new Result(required, spent, rawXp - spent);
    }

    public static final class Result {

        private final long requiredXp;
        private final int spentXp;
        private final int remainingXp;

        private Result(long requiredXp, int spentXp, int remainingXp) {
            this.requiredXp = requiredXp;
            this.spentXp = spentXp;
            this.remainingXp = remainingXp;
        }

        public boolean isAffordable() {
            return spentXp == requiredXp;
        }

        public long getRequiredXp() {
            return requiredXp;
        }

        public int getSpentXp() {
            return spentXp;
        }

        public int getRemainingXp() {
            return remainingXp;
        }
    }
}
