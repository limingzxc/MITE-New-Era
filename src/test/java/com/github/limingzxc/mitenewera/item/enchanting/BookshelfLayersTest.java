package com.github.limingzxc.mitenewera.item.enchanting;

import static com.github.limingzxc.mitenewera.item.enchanting.BookshelfLayers.count;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.util.concurrent.atomic.AtomicInteger;

import org.junit.Test;

/** G02-23 / ADV-002. Each layer already excludes shelves blocked by surrounding paths. */
public class BookshelfLayersTest {

    @Test
    public void emptyUpperLayerPreservesBoundaryCounts() {
        assertCounts(0, 0, count(0, true, () -> 0));
        assertCounts(23, 23, count(23, true, () -> 0));
        assertCounts(24, 24, count(24, true, () -> 0));
    }

    @Test
    public void bothLayersReachTheLimitTogether() {
        assertCounts(15, 15, count(9, true, () -> 6));
        assertCounts(24, 24, count(13, true, () -> 11));
    }

    @Test
    public void onlyTheQuoteCountIsCapped() {
        assertCounts(25, 24, count(13, true, () -> 12));
    }

    @Test
    public void blockedTopNeverReadsTheUpperLayer() {
        AtomicInteger reads = new AtomicInteger();
        BookshelfLayers layers = count(23, false, () -> {
            reads.incrementAndGet();
            return 2;
        });
        assertCounts(23, 23, layers);
        assertEquals(0, reads.get());
    }

    @Test
    public void openTopReadsOnceEvenWhenLowerLayerIsFull() {
        AtomicInteger reads = new AtomicInteger();
        BookshelfLayers layers = count(24, true, reads::incrementAndGet);
        assertCounts(25, 24, layers);
        assertCounts(25, 24, layers);
        assertEquals(1, reads.get());
    }

    @Test
    public void sumDoesNotOverflowAnInt() {
        assertCounts(4294967294L, 24, count(Integer.MAX_VALUE, true, () -> Integer.MAX_VALUE));
    }

    @Test
    public void rejectsNegativeLayerCounts() {
        assertThrows(IllegalArgumentException.class, () -> count(-1, false, () -> 0));
        assertThrows(IllegalArgumentException.class, () -> count(1, true, () -> -1));
    }

    private static void assertCounts(long reachable, int forQuote, BookshelfLayers layers) {
        assertEquals("reachable", reachable, layers.getReachableCount());
        assertEquals("for quote", forQuote, layers.getQuoteCount());
    }
}
