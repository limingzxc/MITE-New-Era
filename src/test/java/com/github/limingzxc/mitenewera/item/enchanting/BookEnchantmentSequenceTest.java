package com.github.limingzxc.mitenewera.item.enchanting;

import static com.github.limingzxc.mitenewera.item.enchanting.EnchantmentBudget.start;
import static java.util.Arrays.asList;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntUnaryOperator;
import java.util.function.LongUnaryOperator;

import org.junit.Test;
import org.junit.runner.JUnitCore;

/** G02-32 / ADV-003. Each entry carries its already determined level, minimum difficulty and weight. */
public class BookEnchantmentSequenceTest {

    private static final Entry A = new Entry(2, 5, 2);
    private static final Entry B = new Entry(5, 10, 3);
    private static final Entry C = new Entry(1, 6, 4);
    private static final Entry D = new Entry(4, 1, 1);
    private static final Entry X = new Entry(3, 1, 6);
    private static final Entry INAPPLICABLE = new Entry(1, 1, 7);

    public static void main(String[] args) {
        JUnitCore.main(args.length == 0 ? new String[] { BookEnchantmentSequenceTest.class.getName() } : args);
    }

    @Test
    public void emptyOrIneligiblePoolNeedsNeitherTicketNorConversion() {
        assertEmpty(select(start(4, 0.5), new Tickets()));
        assertEmpty(select(start(4, 0.5), new Tickets(), INAPPLICABLE, A));
    }

    @Test
    public void singleEntryUsesOnlyTheWeightedTicket() {
        assertConversion(select(start(10, 0.5), new Tickets(3, 2), B), B, 5);
    }

    @Test
    public void conflictLeavesOnlyTwoPicksAndTheBookKeepsTheSecond() {
        // B excludes X even after A is picked. The retained index refers to [B, A].
        Tickets tickets = new Tickets(11, 6, 2, 1).retain(2, 1);
        assertConversion(select(start(40, 0.5), tickets, X, B, A), A, 2);
    }

    @Test
    public void fourLeftStopsBeforeAnotherPickOrIndex() {
        assertConversion(select(start(19, 0.5), new Tickets(6, 0), B, A, D), B, 5);
    }

    @Test
    public void fiveLeftAdmitsOnlyTheExactFitAndIndexZeroKeepsTheFirstPick() {
        Tickets tickets = new Tickets(9, 8, 2, 0).retain(2, 0);
        assertConversion(select(start(20, 0.5), tickets, A, C, B), B, 5);
    }

    @Test
    public void threePicksStopWithBudgetToSpareAndKeepTheLastPick() {
        // B, C, A leave 9. D still fits but must never enter the index draw.
        Tickets tickets = new Tickets(10, 2, 7, 2, 3, 1).retain(3, 2);
        assertConversion(select(start(45, 0.5), tickets, A, B, C, D), A, 2);
    }

    @Test
    public void middlePickPreservesIdentityAndLevelInDrawOrder() {
        Tickets tickets = new Tickets(10, 2, 7, 2, 3, 1).retain(3, 1);
        assertConversion(select(start(45, 0.5), tickets, A, B, C, D), C, 1);
    }

    @Test
    public void weightedBoundsCanExceedTheIntegerRange() {
        Entry left = new Entry(3, 5, Integer.MAX_VALUE);
        Entry right = new Entry(3, 5, Integer.MAX_VALUE);
        long total = 2L * Integer.MAX_VALUE;
        Tickets tickets = new Tickets(total, total - 1, Integer.MAX_VALUE, 0).retain(2, 1);
        assertConversion(select(start(20, 0.5), tickets, left, right), left, 3);
    }

    @Test
    public void invalidSecondWeightTicketStopsBeforeTheBookDraw() {
        for (int invalid : new int[] { -1, 3 }) {
            Tickets tickets = new Tickets(5, 0, 3, invalid);
            assertThrows(IllegalArgumentException.class, () -> select(start(40, 0.5), tickets, A, B));
        }
    }

    @Test
    public void invalidBookIndexIsRejectedWithoutRetry() {
        for (int invalid : new int[] { -1, 2 }) {
            Tickets tickets = new Tickets(5, 0, 3, 2).retain(2, invalid);
            assertThrows(IllegalArgumentException.class, () -> select(start(40, 0.5), tickets, A, B));
        }
    }

    @Test
    public void chargedBudgetAndRepeatedReferenceFailBeforeAnyDraw() {
        EnchantmentBudget initial = start(40, 0.5);
        assertThrows(IllegalArgumentException.class, () -> select(initial.charge(5), new Tickets(), B));
        assertThrows(IllegalArgumentException.class, () -> select(initial, new Tickets(), A, B, A));
    }

    @Test
    public void missingTicketSourceFailsBeforeConsumingTheOther() {
        Tickets none = new Tickets();
        EnchantmentBudget initial = start(40, 0.5);
        assertThrows(NullPointerException.class, () -> draw(initial, asList(A, B), none::weight, null));
        assertThrows(NullPointerException.class, () -> draw(initial, asList(A, B), null, none::index));
        none.assertExhausted();
    }

    private static BookEnchantmentSelection<Entry> select(EnchantmentBudget initial, Tickets tickets,
        Entry... entries) {
        List<Entry> pool = new ArrayList<>(asList(entries));
        long remaining = initial.getRemaining();
        int count = initial.getEntryCount();
        try {
            return draw(initial, pool, tickets::weight, tickets::index);
        } finally {
            tickets.assertExhausted();
            assertEquals(entries.length, pool.size());
            for (int i = 0; i < entries.length; i++) {
                assertSame(entries[i], pool.get(i));
            }
            assertEquals(remaining, initial.getRemaining());
            assertEquals(count, initial.getEntryCount());
        }
    }

    private static BookEnchantmentSelection<Entry> draw(EnchantmentBudget initial, List<Entry> pool,
        LongUnaryOperator weightTicket, IntUnaryOperator indexTicket) {
        return BookEnchantmentSequence.draw(
            initial,
            pool,
            (picked, candidate) -> picked == B && candidate == X,
            entry -> entry != INAPPLICABLE,
            entry -> entry.difficulty,
            entry -> entry.weight,
            weightTicket,
            indexTicket);
    }

    private static void assertEmpty(BookEnchantmentSelection<Entry> result) {
        assertFalse(result.requestsEnchantedBook());
        assertFalse(
            result.getRetained()
                .isPresent());
    }

    private static void assertConversion(BookEnchantmentSelection<Entry> result, Entry expected, int level) {
        assertTrue(result.requestsEnchantedBook());
        Entry retained = result.getRetained()
            .get();
        assertSame(expected, retained);
        assertEquals(level, retained.level);
    }

    private static final class Entry {

        private final int level;
        private final int difficulty;
        private final int weight;

        private Entry(int level, int difficulty, int weight) {
            this.level = level;
            this.difficulty = difficulty;
            this.weight = weight;
        }
    }

    /** Weighted (bound, ticket) pairs followed by an optional single book index. */
    private static final class Tickets {

        private final long[] weights;
        private int cursor;
        private int expectedSize;
        private int retainedIndex;

        private Tickets(long... weights) {
            this.weights = weights;
        }

        private Tickets retain(int size, int index) {
            expectedSize = size;
            retainedIndex = index;
            return this;
        }

        private long weight(long bound) {
            assertTrue("Unexpected weight ticket", cursor < weights.length);
            assertEquals(weights[cursor++], bound);
            return weights[cursor++];
        }

        private int index(int size) {
            assertEquals("Book draw before sequence finished", weights.length, cursor);
            assertTrue("Unexpected book draw", expectedSize > 0);
            assertEquals(expectedSize, size);
            expectedSize = 0;
            return retainedIndex;
        }

        private void assertExhausted() {
            assertEquals(weights.length, cursor);
            assertEquals(0, expectedSize);
        }
    }
}
