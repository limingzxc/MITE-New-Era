package com.github.limingzxc.mitenewera.trade;

import java.util.function.IntUnaryOperator;

/** G03-04 / ADV-015. Base trade amounts before any inventory operation. */
public final class TradeQuantityRules {

    private TradeQuantityRules() {}

    public enum Direction {
        VILLAGER_BUYS,
        VILLAGER_SELLS
    }

    public static final class Quote {

        public final Direction direction;
        public final int items;
        public final int emeralds;

        private Quote(Direction direction, int items, int emeralds) {
            this.direction = direction;
            this.items = items;
            this.emeralds = emeralds;
        }
    }

    /** Profession 0 buys wheat for one emerald. */
    public static Quote buyWheat(IntUnaryOperator nextInt) {
        return new Quote(Direction.VILLAGER_BUYS, drawBaseQuantity(18, 22, nextInt), 1);
    }

    /** Draw once from [min, max) using a bounded source such as Random::nextInt. */
    public static int drawBaseQuantity(int min, int max, IntUnaryOperator nextInt) {
        long width = (long) max - min;
        if (width <= 0 || width > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Range width must be a positive int");
        }
        int offset = nextInt.applyAsInt((int) width);
        if (offset < 0 || offset >= width) throw new IllegalArgumentException("Offset outside draw range");
        return min + offset;
    }

    /** Positive values price one item in emeralds. Negative values price a stack for one emerald. */
    public static Quote sell(int baseQuantity, int itemStackLimit) {
        if (baseQuantity == 0) throw new IllegalArgumentException("Undefined zero sale quantity");
        if (itemStackLimit <= 0) throw new IllegalArgumentException("Item stack limit must be positive");
        if (baseQuantity > 0) return new Quote(Direction.VILLAGER_SELLS, 1, baseQuantity);
        // Widen before negation so even Integer.MIN_VALUE can be capped safely.
        int items = (int) Math.min(-(long) baseQuantity, itemStackLimit);
        return new Quote(Direction.VILLAGER_SELLS, items, 1);
    }
}
