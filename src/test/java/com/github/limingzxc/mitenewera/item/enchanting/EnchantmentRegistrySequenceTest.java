package com.github.limingzxc.mitenewera.item.enchanting;

import static com.github.limingzxc.mitenewera.item.enchanting.EnchantmentBudget.start;
import static java.util.Arrays.asList;
import static java.util.Collections.emptyList;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.LongUnaryOperator;

import org.junit.Test;
import org.junit.runner.JUnitCore;

/** G02-35 / ADV-001, ADV-003. Synthetic slots with a script of (exclusive bound, ticket) pairs. */
public class EnchantmentRegistrySequenceTest {

    public static void main(String[] args) {
        JUnitCore.main(EnchantmentRegistrySequenceTest.class.getName());
    }

    private static final class Entry {

        private final int weight;
        private final int difficulty;
        private final boolean applicable;
        private final int minimum;

        private Entry(int weight, int minimum) {
            this(weight, 99, true, minimum);
        }

        private Entry(int weight, int difficulty, boolean applicable, int minimum) {
            this.weight = weight;
            this.difficulty = difficulty;
            this.applicable = applicable;
            this.minimum = minimum;
        }
    }

    private static final BiPredicate<Entry, Entry> NO_CONFLICTS = (picked, candidate) -> false;

    private final Entry exact = new Entry(2, 10);
    private final Entry expensive = new Entry(40, 1, true, 11);
    private final Entry unsuitable = new Entry(50, 2, false, 1);

    @Test
    public void emptyAndVacantSlotsReadNoFactsAndTakeNoTicket() {
        EnchantmentBudget initial = start(10, 0.5);
        assertSame(initial, draw(initial, emptyList(), NO_CONFLICTS, new Tickets()).getBudget());
        assertSame(initial, draw(initial, asList(null, null), NO_CONFLICTS, new Tickets()).getBudget());
    }

    @Test
    public void onlyOccupiedSlotsSupplyWeightsAndMinimumAloneDeterminesCost() {
        List<Entry> slots = asList(null, expensive, null, exact, unsuitable, null);
        EnchantmentBudget initial = start(10, 0.5);
        assertResult(draw(initial, slots, NO_CONFLICTS, new Tickets(2, 1)), -5, exact);
        assertResult(draw(initial, asList(expensive, null, unsuitable), NO_CONFLICTS, new Tickets()), 10);
    }

    @Test
    public void everyEligibleTicketAgreesWithTheFirstDrawEntryPoint() {
        Entry other = new Entry(3, 4);
        List<Entry> slots = asList(unsuitable, null, exact, expensive, null, other);
        Entry[] expected = { exact, exact, other, other, other };
        for (int ticket = 0; ticket < expected.length; ticket++) {
            Tickets first = new Tickets(5, ticket);
            Entry pick = EnchantmentRegistryDraw
                .drawFirst(10, slots, e -> e.weight, e -> e.difficulty, e -> e.applicable, e -> e.minimum, first)
                .get();
            first.assertExhausted();
            assertSame(expected[ticket], pick);
            assertResult(draw(start(10, 0.5), slots, NO_CONFLICTS, new Tickets(5, ticket)), ticket < 2 ? -5 : 1, pick);
        }
    }

    @Test
    public void threePicksKeepDrawOrderAndStopWithEnoughLeftForAnother() {
        Entry a = new Entry(2, 4);
        Entry b = new Entry(3, 6);
        Entry c = new Entry(4, 8);
        Entry d = new Entry(1, 1);
        List<Entry> slots = new ArrayList<>(asList(null, a, b, null, c, d, null));
        Tickets tickets = new Tickets(10, 2, 7, 2, 3, 1);
        EnchantmentSequence<Entry> result = draw(start(40, 0.5), slots, NO_CONFLICTS, tickets);
        assertResult(result, 7, b, c, a);
        assertThrows(UnsupportedOperationException.class, result.getSelected()::clear);
    }

    @Test
    public void conflictsWithEitherPickLeaveNoThirdTicket() {
        Entry a = new Entry(2, 4);
        Entry x = new Entry(7, 1);
        Entry b = new Entry(3, 6);
        Entry y = new Entry(5, 1);
        BiPredicate<Entry, Entry> conflicts = (p, q) -> (p == a && q == x) || (p == b && q == y);
        List<Entry> slots = asList(a, null, x, b, null, y);
        assertResult(draw(start(40, 0.5), slots, conflicts, new Tickets(17, 0, 8, 0)), 20, a, b);
    }

    @Test
    public void fourLeftStopsButFiveAllowsAnExactFitAndExcludesSix() {
        EnchantmentBudget initial = start(20, 0.5);
        List<Entry> stop = asList(expensive, null, new Entry(1, 1));
        assertResult(draw(initial, stop, NO_CONFLICTS, new Tickets(41, 0)), 4, expensive);
        Entry fit = new Entry(3, 5);
        List<Entry> proceed = asList(exact, null, new Entry(7, 6), fit);
        assertResult(draw(initial, proceed, NO_CONFLICTS, new Tickets(12, 0, 3, 2)), -5, exact, fit);
    }

    @Test
    public void equalObjectsRetainDistinctWeightsAcrossTheIntegerBoundary() {
        String left = new String("same");
        String right = new String("same");
        List<String> slots = asList(left, null, right);
        long max = Integer.MAX_VALUE;
        Tickets tickets = new Tickets(max + 2, max, max, max - 1);
        EnchantmentSequence<String> result = EnchantmentRegistrySequence.draw(
            start(40, 0.5),
            slots,
            e -> e == left ? Integer.MAX_VALUE : 2,
            e -> 99,
            (a, b) -> false,
            e -> true,
            e -> e == left ? 3 : 7,
            tickets);
        tickets.assertExhausted();
        assertResult(result, 20, right, left);
        assertSame(left, slots.get(0));
        assertSame(right, slots.get(2));
    }

    @Test
    public void invalidSecondTicketIsRejectedWithoutRetryOrInputChanges() {
        List<Entry> slots = new ArrayList<>(asList(exact, null, expensive));
        assertThrows(
            IllegalArgumentException.class,
            () -> draw(start(40, 0.5), slots, NO_CONFLICTS, new Tickets(42, 0, 40, 40)));
    }

    @Test
    public void repeatedIdentityAndChargedBudgetAreRejectedBeforeTakingTickets() {
        EnchantmentBudget initial = start(40, 0.5);
        assertThrows(
            IllegalArgumentException.class,
            () -> draw(initial, asList(exact, null, exact), NO_CONFLICTS, new Tickets()));
        assertThrows(
            IllegalArgumentException.class,
            () -> draw(initial.charge(4), asList(null, exact), NO_CONFLICTS, new Tickets()));
    }

    private static EnchantmentSequence<Entry> draw(EnchantmentBudget initial, List<Entry> slots,
        BiPredicate<Entry, Entry> conflicts, Tickets tickets) {
        List<Entry> before = new ArrayList<>(slots);
        long remaining = initial.getRemaining();
        int count = initial.getEntryCount();
        List<Entry> weights = new ArrayList<>();
        List<Entry> difficulties = new ArrayList<>();
        try {
            EnchantmentSequence<Entry> result = EnchantmentRegistrySequence.draw(initial, slots, e -> {
                weights.add(e);
                return e.weight;
            }, e -> {
                difficulties.add(e);
                return e.difficulty;
            }, conflicts, e -> e.applicable, e -> e.minimum, tickets);
            List<Entry> occupied = new ArrayList<>(before);
            occupied.removeIf(e -> e == null);
            assertEquals(occupied, weights);
            assertEquals(occupied, difficulties);
            assertEquals(
                result.getSelected()
                    .size(),
                result.getBudget()
                    .getEntryCount());
            return result;
        } finally {
            tickets.assertExhausted();
            assertEquals(before, slots);
            assertEquals(remaining, initial.getRemaining());
            assertEquals(count, initial.getEntryCount());
        }
    }

    @SafeVarargs
    private static <T> void assertResult(EnchantmentSequence<T> result, long remaining, T... expected) {
        assertEquals(
            remaining,
            result.getBudget()
                .getRemaining());
        assertEquals(
            expected.length,
            result.getBudget()
                .getEntryCount());
        assertEquals(
            expected.length,
            result.getSelected()
                .size());
        for (int i = 0; i < expected.length; i++) {
            assertSame(
                expected[i],
                result.getSelected()
                    .get(i));
        }
    }

    private static final class Tickets implements LongUnaryOperator {

        private final long[] pairs;
        private int index;

        private Tickets(long... pairs) {
            this.pairs = pairs;
        }

        @Override
        public long applyAsLong(long bound) {
            assertTrue("Unexpected ticket request", index < pairs.length);
            assertEquals(pairs[index++], bound);
            return pairs[index++];
        }

        private void assertExhausted() {
            assertEquals(pairs.length, index);
        }
    }
}
