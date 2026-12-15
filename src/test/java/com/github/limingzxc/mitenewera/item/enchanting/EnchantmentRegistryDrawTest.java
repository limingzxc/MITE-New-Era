package com.github.limingzxc.mitenewera.item.enchanting;

import static com.github.limingzxc.mitenewera.item.enchanting.EnchantmentRegistryDraw.drawFirst;
import static java.util.Arrays.asList;
import static java.util.Collections.emptyList;
import static java.util.Collections.singletonList;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.LongUnaryOperator;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

import org.junit.Test;
import org.junit.runner.JUnitCore;

/** G02-31 / ADV-001, ADV-003. Synthetic registry and item facts, with one scripted ticket per draw. */
public class EnchantmentRegistryDrawTest {

    public static void main(String[] args) {
        JUnitCore.main(EnchantmentRegistryDrawTest.class.getName());
    }

    private static final class Entry {

        private final int standardWeight;
        private final int difficulty;
        private final boolean applicable;
        private final int minimum;

        private Entry(int standardWeight, int difficulty, boolean applicable, int minimum) {
            this.standardWeight = standardWeight;
            this.difficulty = difficulty;
            this.applicable = applicable;
            this.minimum = minimum;
        }
    }

    private static final ToIntFunction<Entry> WEIGHT = entry -> entry.standardWeight;
    private static final ToIntFunction<Entry> DIFFICULTY = entry -> entry.difficulty;
    private static final Predicate<Entry> APPLICABLE = entry -> entry.applicable;
    private static final ToIntFunction<Entry> MINIMUM = entry -> entry.minimum;
    private static final LongUnaryOperator NO_DRAW = bound -> {
        throw new AssertionError("Unexpected ticket request with bound " + bound);
    };

    private final Entry exact = new Entry(2, 99, true, 10);
    private final Entry expensive = new Entry(40, 1, true, 11);
    private final Entry unsuitable = new Entry(50, 2, false, 1);

    @Test
    public void sparseRegistryUsesExternalMinimumEvenWhenDifficultyDisagrees() {
        List<Entry> slots = asList(null, expensive, null, exact, unsuitable, null);
        List<Entry> difficultyReads = new ArrayList<>();
        Ticket ticket = new Ticket(2, 1);
        Optional<Entry> result = drawFirst(10, slots, WEIGHT, entry -> {
            difficultyReads.add(entry);
            return entry.difficulty;
        }, APPLICABLE, MINIMUM, ticket);

        assertSame(exact, result.get());
        assertEquals(1, ticket.calls);
        assertEquals(asList(expensive, exact, unsuitable), difficultyReads);
        assertEquals(asList(null, expensive, null, exact, unsuitable, null), slots);
    }

    @Test
    public void emptyAndVacantRegistriesReadNoFactsAndTakeNoTicket() {
        assertFalse(drawFirst(10, emptyList(), WEIGHT, DIFFICULTY, APPLICABLE, MINIMUM, NO_DRAW).isPresent());
        assertFalse(drawFirst(10, asList(null, null), WEIGHT, DIFFICULTY, APPLICABLE, MINIMUM, NO_DRAW).isPresent());
    }

    @Test
    public void allExcludedEntriesTakeNoTicket() {
        List<Entry> slots = asList(expensive, null, unsuitable);
        assertFalse(drawFirst(10, slots, WEIGHT, DIFFICULTY, APPLICABLE, MINIMUM, NO_DRAW).isPresent());
    }

    @Test
    public void onlyEligibleStandardWeightsOwnTicketsInSlotOrder() {
        Entry other = new Entry(3, 7, true, 4);
        List<Entry> slots = asList(null, unsuitable, exact, null, expensive, other, null);
        Entry[] expected = { exact, exact, other, other, other };
        for (int i = 0; i < expected.length; i++) {
            Ticket ticket = new Ticket(5, i);
            assertSame(expected[i], drawFirst(10, slots, WEIGHT, DIFFICULTY, APPLICABLE, MINIMUM, ticket).get());
            assertEquals(1, ticket.calls);
        }
    }

    @Test
    public void largeTotalPreservesTheFirstTicketOfTheSecondEntry() {
        Entry heavy = new Entry(Integer.MAX_VALUE, 1, true, 2);
        Ticket ticket = new Ticket(Integer.MAX_VALUE + 2L, Integer.MAX_VALUE);
        List<Entry> slots = asList(heavy, null, exact);
        assertSame(exact, drawFirst(10, slots, WEIGHT, DIFFICULTY, APPLICABLE, MINIMUM, ticket).get());
        assertEquals(1, ticket.calls);
    }

    @Test
    public void invalidTicketIsRejectedWithoutRetry() {
        List<Entry> slots = singletonList(exact);
        for (int value : new int[] { -1, 2 }) {
            Ticket ticket = new Ticket(2, value);
            assertThrows(
                IllegalArgumentException.class,
                () -> drawFirst(10, slots, WEIGHT, DIFFICULTY, APPLICABLE, MINIMUM, ticket));
            assertEquals(1, ticket.calls);
        }
    }

    @Test
    public void invalidWeightOrMinimumIsRejectedBeforeTakingATicket() {
        List<Entry> slots = singletonList(exact);
        assertThrows(
            IllegalArgumentException.class,
            () -> drawFirst(10, slots, entry -> 0, DIFFICULTY, APPLICABLE, MINIMUM, NO_DRAW));
        assertThrows(
            IllegalArgumentException.class,
            () -> drawFirst(10, slots, WEIGHT, DIFFICULTY, APPLICABLE, entry -> -1, NO_DRAW));
    }

    @Test
    public void absentItemFactsAreRejectedEvenWithoutRegistrations() {
        assertThrows(
            NullPointerException.class,
            () -> drawFirst(10, emptyList(), WEIGHT, DIFFICULTY, null, MINIMUM, NO_DRAW));
        assertThrows(
            NullPointerException.class,
            () -> drawFirst(10, emptyList(), WEIGHT, DIFFICULTY, APPLICABLE, null, NO_DRAW));
    }

    private static final class Ticket implements LongUnaryOperator {

        private final long expectedBound;
        private final long value;
        private int calls;

        private Ticket(long expectedBound, long value) {
            this.expectedBound = expectedBound;
            this.value = value;
        }

        @Override
        public long applyAsLong(long bound) {
            calls++;
            assertEquals(expectedBound, bound);
            return value;
        }
    }
}
