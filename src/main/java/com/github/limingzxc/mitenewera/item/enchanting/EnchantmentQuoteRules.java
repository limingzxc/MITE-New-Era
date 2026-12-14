package com.github.limingzxc.mitenewera.item.enchanting;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** G02-01 / ADV-002. The caller supplies reachable shelves, item facts and the two ratio offsets. */
public final class EnchantmentQuoteRules {

    private static final int MAX_BOOKSHELVES = 24;
    private static final BigDecimal THREE = BigDecimal.valueOf(3);

    private EnchantmentQuoteRules() {}

    public enum TableType {
        EMERALD,
        OTHER
    }

    public enum ItemKind {
        REGULAR,
        WATER_BOTTLE,
        UNENCHANTED_GOLDEN_APPLE
    }

    public static final class Quotes {

        private final int first;
        private final int second;
        private final int third;

        private Quotes(int first, int second, int third) {
            this.first = first;
            this.second = second;
            this.third = third;
        }

        public int getFirst() {
            return first;
        }

        public int getSecond() {
            return second;
        }

        public int getThird() {
            return third;
        }
    }

    /** Offsets are independent additions to the first two ratios, each in [-0.1, 0.1). */
    public static Quotes quote(int reachableBookshelves, TableType table, ItemKind item, int enchantability,
        double firstOffset, double secondOffset) {
        if (reachableBookshelves < 0 || table == null || item == null) {
            throw new IllegalArgumentException("Expected nonnegative shelves and explicit table and item kinds");
        }
        checkOffset(firstOffset);
        checkOffset(secondOffset);
        if (item == ItemKind.WATER_BOTTLE || item == ItemKind.UNENCHANTED_GOLDEN_APPLE) {
            return new Quotes(2, 2, 2);
        }
        if (enchantability <= 0) {
            return new Quotes(0, 0, 0);
        }

        int shelves = Math.min(reachableBookshelves, MAX_BOOKSHELVES);
        int power = (1 + shelves) * (table == TableType.EMERALD ? 2 : 4);
        int effective = effectivePower(power, enchantability);
        int first = adjustedQuote(effective, 1, firstOffset);
        int second = adjustedQuote(effective, 2, secondOffset);
        return new Quotes(first, second, effective);
    }

    private static void checkOffset(double offset) {
        if (!(offset >= -0.1 && offset < 0.1)) {
            throw new IllegalArgumentException("Quote offset must be in [-0.1, 0.1)");
        }
    }

    private static int effectivePower(int power, int enchantability) {
        int full = Math.min(power, enchantability);
        int half = Math.min(power - full, enchantability);
        int quarter = Math.min(power - full - half, enchantability);
        return (int) Math.round(full + half * 0.5 + quarter * 0.25);
    }

    private static int adjustedQuote(int power, int tier, double offset) {
        // Keep thirds exact until rounding. For example, 15 * (1/3 - 0.1) must round from 3.5 to 4.
        BigDecimal numerator = BigDecimal.valueOf(offset)
            .multiply(THREE)
            .add(BigDecimal.valueOf(tier))
            .multiply(BigDecimal.valueOf(power));
        int rounded = numerator.divide(THREE, 0, RoundingMode.HALF_UP)
            .intValueExact();
        return Math.max(1, rounded);
    }
}
