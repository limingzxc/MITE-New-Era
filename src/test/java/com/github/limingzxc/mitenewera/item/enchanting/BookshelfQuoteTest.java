package com.github.limingzxc.mitenewera.item.enchanting;

import static com.github.limingzxc.mitenewera.item.enchanting.BookshelfQuote.forRegularItem;
import static com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.TableType.EMERALD;
import static com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.TableType.OTHER;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.util.concurrent.atomic.AtomicInteger;

import org.junit.Test;

import com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.Quotes;

/** G02-25 / ADV-002. Check both counts and all three offers from the same calculation. */
public class BookshelfQuoteTest {

    @Test
    public void blockedTopSkipsUpperLayer() {
        AtomicInteger reads = new AtomicInteger();
        BookshelfQuote result = forRegularItem(23, false, reads::incrementAndGet, OTHER, 100, 0, 0);
        assertResult(23, 23, 32, 64, 96, result);
        assertEquals(0, reads.get());
    }

    @Test
    public void openTopReadsOnceAndUsesTheChosenTable() {
        AtomicInteger reads = new AtomicInteger();
        BookshelfQuote result = forRegularItem(3, true, () -> {
            reads.incrementAndGet();
            return 2;
        }, EMERALD, 100, 0, 0);
        assertResult(5, 5, 4, 8, 12, result);
        assertResult(5, 5, 4, 8, 12, result);
        assertEquals(1, reads.get());
        assertResult(5, 5, 8, 16, 24, forRegularItem(3, true, () -> 2, OTHER, 100, 0, 0));
    }

    @Test
    public void quoteStopsAtTwentyFourButCountingContinues() {
        assertResult(24, 24, 33, 67, 100, forRegularItem(12, true, () -> 12, OTHER, 100, 0, 0));
        AtomicInteger reads = new AtomicInteger();
        BookshelfQuote result = forRegularItem(24, true, reads::incrementAndGet, OTHER, 100, 0, 0);
        assertResult(25, 24, 33, 67, 100, result);
        assertEquals(1, reads.get());
        assertResult(25, 24, 17, 33, 50, forRegularItem(12, true, () -> 13, EMERALD, 100, 0, 0));
    }

    @Test
    public void largeTotalsStayInLongRange() {
        BookshelfQuote result = forRegularItem(Integer.MAX_VALUE, true, () -> Integer.MAX_VALUE, OTHER, 100, 0, 0);
        assertResult(4294967294L, 24, 33, 67, 100, result);
    }

    @Test
    public void roundsCombinedBandsBeforePricing() {
        // P=8 gives 6.5 -> 7 before the second tier. At P=12 the two partial bands sum to 3.
        assertResult(1, 1, 2, 5, 7, forRegularItem(0, true, () -> 1, OTHER, 5, 0, 0));
        assertResult(2, 2, 3, 5, 8, forRegularItem(1, true, () -> 1, OTHER, 5, 0, 0));
        assertResult(25, 24, 4, 7, 11, forRegularItem(13, true, () -> 12, OTHER, 6, 0, 0));
    }

    @Test
    public void nonEnchantableItemsStillReportShelves() {
        assertResult(25, 24, 0, 0, 0, forRegularItem(13, true, () -> 12, OTHER, 0, 0, 0));
        assertResult(25, 24, 0, 0, 0, forRegularItem(13, true, () -> 12, OTHER, -1, 0, 0));
    }

    @Test
    public void eachOffsetChangesOnlyItsOwnTier() {
        assertResult(25, 24, 23, 67, 100, forRegularItem(13, true, () -> 12, OTHER, 100, -0.1, 0));
        assertResult(25, 24, 33, 76, 100, forRegularItem(13, true, () -> 12, OTHER, 100, 0, 0.09));
        assertResult(25, 24, 23, 76, 100, forRegularItem(13, true, () -> 12, OTHER, 100, -0.1, 0.09));
    }

    @Test
    public void emptyLayersKeepTheMinimumOffer() {
        assertResult(0, 0, 1, 1, 2, forRegularItem(0, true, () -> 0, EMERALD, 1, -0.1, 0));
    }

    @Test
    public void rejectsInvalidLayerAndQuoteInputs() {
        assertThrows(IllegalArgumentException.class, () -> forRegularItem(-1, false, () -> 0, OTHER, 5, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> forRegularItem(0, true, () -> -1, OTHER, 5, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> forRegularItem(0, true, () -> 0, null, 5, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> forRegularItem(0, true, () -> 0, OTHER, 5, 0.1, 0));
        assertThrows(IllegalArgumentException.class, () -> forRegularItem(0, true, () -> 0, OTHER, 5, 0, 0.1));
    }

    private static void assertResult(long reachable, int capped, int first, int second, int third,
        BookshelfQuote result) {
        assertEquals("reachable", reachable, result.getReachableCount());
        assertEquals("for quote", capped, result.getQuoteCount());
        Quotes quotes = result.getQuotes();
        assertEquals("first", first, quotes.getFirst());
        assertEquals("second", second, quotes.getSecond());
        assertEquals("third", third, quotes.getThird());
    }
}
