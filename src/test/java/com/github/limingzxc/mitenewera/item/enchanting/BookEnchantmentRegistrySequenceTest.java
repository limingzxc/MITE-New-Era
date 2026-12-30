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
import java.util.function.BiPredicate;
import java.util.function.IntUnaryOperator;
import java.util.function.LongUnaryOperator;

import org.junit.Test;

/** G02-39 / ADV-001, ADV-003. Synthetic pre-levelled entries, with separate registry and minimum difficulties. */
public class BookEnchantmentRegistrySequenceTest {

    private static final Entry A = new Entry(2, 2, 99, 5);
    private static final Entry B = new Entry(5, 3, 1, 10);
    private static final Entry C = new Entry(1, 4, 3, 6);
    private static final Entry D = new Entry(4, 1, 4, 1);
    private static final Entry X = new Entry(3, 7, 2, 1);
    private static final Entry Y = new Entry(2, 9, 1, 1);
    private static final BiPredicate<Entry, Entry> CONFLICTS = (picked, candidate) -> picked == B && candidate == X;

    @Test
    public void emptyVacantAndIneligibleSlotsNeedNoTicketsOrConversion() {
        assertEmpty(draw(5, new Tickets()));
        assertEmpty(draw(5, new Tickets(), null, null));
        assertEmpty(draw(5, new Tickets(), null, Y, null, B));
    }

    @Test
    public void minimumAloneDeterminesEligibilityAndOneHitNeedsNoIndex() {
        assertKept(draw(5, new Tickets(2, 1), null, A, null, B, Y, null), A, 2);
    }

    @Test
    public void everyTicketUsesTheStandardWeightsOfOccupiedEligibleSlots() {
        for (int ticket = 0; ticket < 5; ticket++) {
            BookEnchantmentSelection<Entry> result = draw(10, new Tickets(5, ticket), Y, null, A, null, B);
            if (ticket < 2) {
                assertKept(result, A, 2);
            } else {
                assertKept(result, B, 5);
            }
        }
    }

    @Test
    public void conflictLeavesTwoHitsInReverseSlotOrder() {
        assertKept(draw(40, new Tickets(12, 9, 2, 1).retain(2, 0), X, null, A, null, B), B, 5);
        assertKept(draw(40, new Tickets(12, 9, 2, 1).retain(2, 1), X, null, A, null, B), A, 2);
    }

    @Test
    public void chargingTheMinimumLeavesFiveForAOrStopsAtFour() {
        assertKept(draw(20, new Tickets(9, 8, 2, 0).retain(2, 1), A, null, C, B), A, 2);
        assertKept(draw(19, new Tickets(9, 8), A, null, C, B), B, 5);
    }

    @Test
    public void eachIndexAddressesTheThreeHitsEvenWithBudgetForAFourth() {
        // B, C, A leave 9. D fits but is never drawn.
        Entry[] hits = { B, C, A };
        for (int index = 0; index < hits.length; index++) {
            Tickets tickets = new Tickets(10, 2, 7, 2, 3, 1).retain(3, index);
            assertKept(draw(45, tickets, null, A, B, null, C, D), hits[index], hits[index].level);
        }
    }

    @Test
    public void compactListAndSparseSlotsAgreeOnTheSameDraws() {
        for (int index = 0; index < 2; index++) {
            Tickets sparse = new Tickets(16, 9, 2, 0).retain(2, index);
            BookEnchantmentSelection<Entry> actual = draw(20, sparse, X, null, A, B, null, Y, C);
            Tickets compact = new Tickets(16, 9, 2, 0).retain(2, index);
            BookEnchantmentSelection<Entry> expected = BookEnchantmentSequence.draw(
                start(20, 0.5),
                asList(X, A, B, Y, C),
                CONFLICTS,
                e -> e != Y,
                e -> e.minimum,
                e -> e.weight,
                compact::weight,
                compact::index);
            compact.assertComplete();
            assertEquals(expected.requestsEnchantedBook(), actual.requestsEnchantedBook());
            assertSame(
                expected.getRetained()
                    .get(),
                actual.getRetained()
                    .get());
        }
    }

    @Test
    public void invalidSecondWeightTicketNeverReachesRetention() {
        for (int bad : new int[] { -1, 2 }) {
            Tickets tickets = new Tickets(12, 9, 2, bad);
            assertThrows(IllegalArgumentException.class, () -> draw(40, tickets, X, null, A, B));
        }
    }

    @Test
    public void invalidIndexUsesTheHitCountAndDoesNotRetry() {
        for (int bad : new int[] { -1, 2 }) {
            Tickets tickets = new Tickets(12, 9, 2, 0).retain(2, bad);
            assertThrows(IllegalArgumentException.class, () -> draw(40, tickets, X, null, A, B));
        }
    }

    @Test
    public void chargedBudgetRepeatedEntryAndMissingSourcesFailBeforeDrawing() {
        EnchantmentBudget budget = start(40, 0.5);
        LongUnaryOperator weight = bound -> { throw new AssertionError("Unexpected weight ticket"); };
        IntUnaryOperator index = bound -> { throw new AssertionError("Unexpected book index"); };
        assertThrows(IllegalArgumentException.class, () -> select(budget.charge(5), weight, index, A, null, B));
        assertThrows(IllegalArgumentException.class, () -> select(budget, weight, index, A, null, A));
        assertThrows(NullPointerException.class, () -> select(budget, null, index, A, null, B));
        assertThrows(NullPointerException.class, () -> select(budget, weight, null, A, null, B));
    }

    private static BookEnchantmentSelection<Entry> draw(int budget, Tickets tickets, Entry... slots) {
        try {
            return select(start(budget, 0.5), tickets::weight, tickets::index, slots);
        } finally {
            tickets.assertComplete();
        }
    }

    private static BookEnchantmentSelection<Entry> select(EnchantmentBudget budget, LongUnaryOperator weight,
        IntUnaryOperator index, Entry... entries) {
        List<Entry> slots = new ArrayList<>(asList(entries));
        long remaining = budget.getRemaining();
        int count = budget.getEntryCount();
        List<Entry> registered = new ArrayList<>();
        try {
            BookEnchantmentSelection<Entry> result = BookEnchantmentRegistrySequence
                .draw(budget, slots, e -> e.weight, e -> {
                    registered.add(e);
                    return e.difficulty;
                }, CONFLICTS, e -> e != Y, e -> e.minimum, weight, index);
            List<Entry> occupied = new ArrayList<>(asList(entries));
            occupied.removeIf(e -> e == null);
            assertEquals(occupied, registered);
            return result;
        } finally {
            assertEquals(asList(entries), slots);
            assertEquals(remaining, budget.getRemaining());
            assertEquals(count, budget.getEntryCount());
        }
    }

    private static void assertEmpty(BookEnchantmentSelection<Entry> result) {
        assertFalse(result.requestsEnchantedBook());
        assertFalse(
            result.getRetained()
                .isPresent());
    }

    private static void assertKept(BookEnchantmentSelection<Entry> result, Entry expected, int level) {
        assertTrue(result.requestsEnchantedBook());
        Entry retained = result.getRetained()
            .get();
        assertSame(expected, retained);
        assertEquals(level, retained.level);
    }

    private static final class Entry {

        private final int level;
        private final int weight;
        private final int difficulty;
        private final int minimum;

        Entry(int level, int weight, int difficulty, int minimum) {
            this.level = level;
            this.weight = weight;
            this.difficulty = difficulty;
            this.minimum = minimum;
        }
    }

    private static final class Tickets {

        private final long[] weights;
        private int used;
        private int hits;
        private int choice;

        Tickets(long... boundTicketPairs) {
            weights = boundTicketPairs;
        }

        Tickets retain(int size, int index) {
            hits = size;
            choice = index;
            return this;
        }

        long weight(long bound) {
            assertTrue("Unexpected weight ticket", used < weights.length);
            assertEquals(weights[used++], bound);
            return weights[used++];
        }

        int index(int bound) {
            assertEquals("Unfinished sequence", weights.length, used);
            assertTrue("Unexpected book index", hits > 1);
            assertEquals(hits, bound);
            hits = 0;
            return choice;
        }

        void assertComplete() {
            assertEquals(weights.length, used);
            assertEquals("Missing book index", 0, hits);
        }
    }
}
