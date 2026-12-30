package com.github.limingzxc.mitenewera.item.enchanting;

import java.math.BigDecimal;

/** G02-08 / ADV-003. Immutable budget for a sequence of externally selected enchantments. */
public final class EnchantmentBudget {

    private static final int ENTRY_COST = 5;
    private static final int MINIMUM_TO_CONTINUE = 5;
    private static final int MAX_ENTRIES = 3;

    private final long remaining;
    private final int entryCount;

    private EnchantmentBudget(long remaining, int entryCount) {
        this.remaining = remaining;
        this.entryCount = entryCount;
    }

    public static EnchantmentBudget start(int quote, double roll) {
        if (quote < 0 || !(roll >= 0 && roll < 1)) {
            throw new IllegalArgumentException("Expected a nonnegative quote and a roll in [0, 1)");
        }
        // Keep 0.75 + U / 2 below 1.25 even for Math.nextDown(1.0). Truncate only the final product.
        long scaled = BigDecimal.valueOf(roll)
            .multiply(BigDecimal.valueOf(0.5))
            .add(BigDecimal.valueOf(0.75))
            .multiply(BigDecimal.valueOf(quote))
            .longValue();
        return new EnchantmentBudget(Math.max(1, scaled), 0);
    }

    /** The minimum difficulty must fit before the extra cost, which can leave a negative balance. */
    public EnchantmentBudget charge(int minimumDifficulty) {
        if (isStopped()) {
            throw new IllegalStateException("Enchantment selection has stopped");
        }
        if (minimumDifficulty < 0 || minimumDifficulty > remaining) {
            throw new IllegalArgumentException("Minimum difficulty must be within the remaining budget");
        }
        return new EnchantmentBudget(remaining - minimumDifficulty - ENTRY_COST, entryCount + 1);
    }

    public long getRemaining() {
        return remaining;
    }

    public int getEntryCount() {
        return entryCount;
    }

    /** The continuation threshold applies only after charging an entry. */
    public boolean isStopped() {
        return entryCount >= MAX_ENTRIES || (entryCount > 0 && remaining < MINIMUM_TO_CONTINUE);
    }
}
