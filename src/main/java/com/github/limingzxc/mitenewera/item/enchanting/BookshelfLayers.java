package com.github.limingzxc.mitenewera.item.enchanting;

import java.util.function.IntSupplier;

/** G02-23 / ADV-002. Both layer counts already account for surrounding paths. */
public final class BookshelfLayers {

    private static final int QUOTE_LIMIT = 24;

    private final long reachableCount;

    private BookshelfLayers(long reachableCount) {
        this.reachableCount = reachableCount;
    }

    /** Read the upper layer only when the space above the table is passable, even at the quote limit. */
    public static BookshelfLayers count(int lower, boolean aboveTablePassable, IntSupplier upper) {
        long total = checkedCount(lower);
        if (aboveTablePassable) {
            total += checkedCount(upper.getAsInt());
        }
        return new BookshelfLayers(total);
    }

    private static int checkedCount(int count) {
        if (count < 0) {
            throw new IllegalArgumentException("Expected a nonnegative bookshelf count");
        }
        return count;
    }

    public long getReachableCount() {
        return reachableCount;
    }

    public int getQuoteCount() {
        return (int) Math.min(reachableCount, QUOTE_LIMIT);
    }
}
