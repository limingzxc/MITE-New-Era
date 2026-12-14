package com.github.limingzxc.mitenewera.item.enchanting;

import java.util.function.IntSupplier;

import com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.ItemKind;
import com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.Quotes;
import com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.TableType;

/** G02-25 / ADV-002. Shelf counts and the three displayed offers for one regular item. */
public final class BookshelfQuote {

    private final BookshelfLayers shelves;
    private final Quotes quotes;

    private BookshelfQuote(BookshelfLayers shelves, Quotes quotes) {
        this.shelves = shelves;
        this.quotes = quotes;
    }

    /** Both layers already account for surrounding paths. Only a passable table top permits an upper read. */
    public static BookshelfQuote forRegularItem(int lower, boolean aboveTablePassable, IntSupplier upper,
        TableType table, int enchantability, double firstOffset, double secondOffset) {
        BookshelfLayers shelves = BookshelfLayers.count(lower, aboveTablePassable, upper);
        Quotes quotes = EnchantmentQuoteRules.quote(
            shelves.getQuoteCount(),
            table,
            ItemKind.REGULAR,
            enchantability,
            firstOffset,
            secondOffset);
        return new BookshelfQuote(shelves, quotes);
    }

    public long getReachableCount() {
        return shelves.getReachableCount();
    }

    public int getQuoteCount() {
        return shelves.getQuoteCount();
    }

    public Quotes getQuotes() {
        return quotes;
    }
}
