package com.github.limingzxc.mitenewera.item.enchanting;

import static com.github.limingzxc.mitenewera.item.enchanting.EnchantmentCandidateDraw.draw;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.LongUnaryOperator;

import org.junit.Test;

import com.github.limingzxc.mitenewera.item.enchanting.EnchantmentCandidateDraw.Candidate;

/** G02-20 / ADV-003. Script each ticket and verify the bound as well as the selected entry. */
public class EnchantmentCandidateDrawTest {

    private static final LongUnaryOperator NO_DRAW = bound -> {
        throw new AssertionError("Unexpected draw with bound " + bound);
    };

    @Test
    public void exactBudgetQualifiesButInapplicableAndOverBudgetWeightsDoNotCount() {
        Object entry = new Object();
        List<Candidate<Object>> pool = Arrays.asList(
            new Candidate<>(new Object(), false, 1, 50),
            new Candidate<>(entry, true, 10, 4),
            new Candidate<>(new Object(), true, 11, 60));
        Ticket ticket = new Ticket(4, 3);
        assertSame(entry, draw(10, pool, ticket).get());
        ticket.assertUsedOnce();
    }

    @Test
    public void emptyInputDoesNotDraw() {
        assertFalse(draw(10, Collections.emptyList(), NO_DRAW).isPresent());
    }

    @Test
    public void noEligibleEntryDoesNotDraw() {
        List<Candidate<String>> pool = Arrays.asList(
            new Candidate<>("A", false, 10, 2),
            new Candidate<>("B", true, 11, 3));
        assertFalse(draw(10, pool, NO_DRAW).isPresent());
    }

    @Test
    public void eachEligibleEntryOwnsItsWeightInInputOrder() {
        List<Candidate<String>> pool = Arrays.asList(
            new Candidate<>("A", true, 7, 2),
            new Candidate<>("X", false, 1, 7),
            new Candidate<>("B", true, 10, 3),
            new Candidate<>("Y", true, 11, 8),
            new Candidate<>("C", true, 1, 1));
        String[] expected = { "A", "A", "B", "B", "B", "C" };
        for (int i = 0; i < expected.length; i++) {
            Ticket ticket = new Ticket(6, i);
            assertEquals(expected[i], draw(10, pool, ticket).get());
            ticket.assertUsedOnce();
        }
    }

    @Test
    public void cumulativeWeightAndBudgetCanExceedIntRange() {
        long max = Integer.MAX_VALUE;
        List<Candidate<String>> pool = Arrays.asList(
            new Candidate<>("A", true, 0, Integer.MAX_VALUE),
            new Candidate<>("B", true, Integer.MAX_VALUE, 2));
        Ticket lastA = new Ticket(max + 2, max - 1);
        Ticket firstB = new Ticket(max + 2, max);
        assertEquals("A", draw(max + 1, pool, lastA).get());
        assertEquals("B", draw(max + 1, pool, firstB).get());
        lastA.assertUsedOnce();
        firstB.assertUsedOnce();
    }

    @Test
    public void negativeBudgetOrDifficultyAndNonpositiveWeightAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> draw(-1, Collections.emptyList(), NO_DRAW));
        assertThrows(IllegalArgumentException.class, () -> new Candidate<>("A", true, -1, 1));
        assertThrows(IllegalArgumentException.class, () -> new Candidate<>("A", true, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new Candidate<>("A", true, 0, -1));
    }

    @Test
    public void outOfRangeTicketsAreRejectedWithoutRetry() {
        List<Candidate<String>> pool = Collections.singletonList(new Candidate<>("A", true, 0, 3));
        for (int invalid : new int[] { -1, 3 }) {
            Ticket ticket = new Ticket(3, invalid);
            assertThrows(IllegalArgumentException.class, () -> draw(0, pool, ticket));
            ticket.assertUsedOnce();
        }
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
            assertEquals(expectedBound, bound);
            calls++;
            return value;
        }

        private void assertUsedOnce() {
            assertEquals(1, calls);
        }
    }
}
