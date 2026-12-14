package com.github.limingzxc.mitenewera.item.enchanting;

import static com.github.limingzxc.mitenewera.item.enchanting.EnchantmentBudget.start;
import static com.github.limingzxc.mitenewera.item.enchanting.EnchantmentBudgetDraw.draw;
import static java.util.Arrays.asList;
import static java.util.Collections.emptyList;
import static java.util.Collections.singletonList;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

import java.util.List;
import java.util.function.LongUnaryOperator;

import org.junit.Test;

/** G02-28 / ADV-003. Fixed budgets, candidate facts and tickets for one step at a time. */
public class EnchantmentBudgetDrawTest {

    private static final LongUnaryOperator NO_TICKET = bound -> {
        throw new AssertionError("Unexpected ticket request with bound " + bound);
    };

    @Test
    public void fourLeftStopsBeforeAnyFurtherLookup() {
        EnchantmentBudgetDraw<String> first = firstPick(20, 11);
        assertBudget(first.getBudget(), 4, 1, true);
        assertStopped(first.getBudget(), singletonList("A"));
    }

    @Test
    public void fiveLeftAdmitsAnExactFitButNotTheOriginalBudget() {
        EnchantmentBudgetDraw<String> first = firstPick(20, 10);
        assertBudget(first.getBudget(), 5, 1, false);
        Ticket ticket = new Ticket(1, 0);
        EnchantmentBudgetDraw<String> next = draw(
            first.getBudget(),
            singletonList("A"),
            asList("B", "C"),
            (a, b) -> false,
            entry -> true,
            entry -> "B".equals(entry) ? 6 : 5,
            entry -> 1,
            ticket);
        ticket.assertUsedOnce();
        assertSame(
            "C",
            next.getPicked()
                .get());
        assertBudget(next.getBudget(), -5, 2, true);
        assertBudget(first.getBudget(), 5, 1, false);
    }

    @Test
    public void initialFourStillAllowsTheFirstPick() {
        assertBudget(firstPick(4, 4).getBudget(), -5, 1, true);
    }

    @Test
    public void thirdPickStopsWithBudgetToSpare() {
        EnchantmentBudget before = start(40, 0.5).charge(4)
            .charge(6);
        Ticket ticket = new Ticket(2, 1);
        EnchantmentBudgetDraw<String> third = draw(
            before,
            asList("A", "B"),
            singletonList("C"),
            (a, b) -> false,
            entry -> true,
            entry -> 8,
            entry -> 2,
            ticket);
        ticket.assertUsedOnce();
        assertSame(
            "C",
            third.getPicked()
                .get());
        assertBudget(before, 20, 2, false);
        assertBudget(third.getBudget(), 7, 3, true);
        assertStopped(third.getBudget(), asList("A", "B", "C"));
    }

    @Test
    public void conflictsWithEitherPickLeaveNoCandidatesToPrice() {
        EnchantmentBudget before = start(40, 0.5).charge(4)
            .charge(6);
        EnchantmentBudgetDraw<String> result = draw(
            before,
            asList("A", "B"),
            asList("X", "Y"),
            (a, b) -> ("A".equals(a) && "X".equals(b)) || ("B".equals(a) && "Y".equals(b)),
            entry -> unexpectedLookup(),
            entry -> unexpectedLookup(),
            entry -> unexpectedLookup(),
            NO_TICKET);
        assertFalse(
            result.getPicked()
                .isPresent());
        assertSame(before, result.getBudget());
    }

    @Test
    public void inapplicableAndOverBudgetEntriesLeaveBudgetUntouched() {
        EnchantmentBudget before = start(20, 0.5).charge(10);
        EnchantmentBudgetDraw<String> result = draw(
            before,
            singletonList("A"),
            asList("U", "O"),
            (a, b) -> false,
            entry -> !"U".equals(entry),
            entry -> "O".equals(entry) ? 6 : 1,
            entry -> 10,
            NO_TICKET);
        assertFalse(
            result.getPicked()
                .isPresent());
        assertSame(before, result.getBudget());
    }

    @Test
    public void ticketBoundariesChargeOnlyTheChosenObjectAtItsScreenedDifficulty() {
        // Equal values with distinct identities must retain their own supplied costs.
        String left = new String("entry");
        String right = new String("entry");
        List<String> selected = singletonList("A");
        List<String> remaining = asList("X", left, "U", "O", right);
        EnchantmentBudget before = start(30, 0.5).charge(5);
        for (int value = 0; value < 5; value++) {
            Ticket ticket = new Ticket(5, value);
            int[] prices = new int[2];
            EnchantmentBudgetDraw<String> result = draw(
                before,
                selected,
                remaining,
                (a, b) -> "A".equals(a) && "X".equals(b),
                entry -> !"U".equals(entry),
                entry -> {
                    if ("X".equals(entry)) throw new AssertionError("Conflicting entry");
                    if ("U".equals(entry)) return 1;
                    if ("O".equals(entry)) return 21;
                    int index = entry == left ? 0 : 1;
                    assertEquals(1, ++prices[index]);
                    return entry == left ? 7 : 11;
                },
                entry -> entry == left ? 2 : 3,
                ticket);
            ticket.assertUsedOnce();
            assertSame(
                value < 2 ? left : right,
                result.getPicked()
                    .get());
            assertBudget(result.getBudget(), value < 2 ? 8 : 4, 2, value >= 2);
            assertBudget(before, 20, 1, false);
            assertEquals(singletonList("A"), selected);
            assertEquals(asList("X", left, "U", "O", right), remaining);
            assertSame(left, remaining.get(1));
            assertSame(right, remaining.get(4));
        }
    }

    @Test
    public void invalidTicketIsNotRetried() {
        EnchantmentBudget before = start(20, 0.5);
        List<String> pool = singletonList("A");
        for (int invalid : new int[] { -1, 3 }) {
            Ticket ticket = new Ticket(3, invalid);
            assertThrows(
                IllegalArgumentException.class,
                () -> draw(before, emptyList(), pool, (a, b) -> false, e -> true, e -> 5, e -> 3, ticket));
            ticket.assertUsedOnce();
            assertBudget(before, 20, 0, false);
            assertEquals(singletonList("A"), pool);
        }
    }

    private static EnchantmentBudgetDraw<String> firstPick(int quote, int cost) {
        Ticket ticket = new Ticket(1, 0);
        EnchantmentBudgetDraw<String> result = draw(
            start(quote, 0.5),
            emptyList(),
            singletonList("A"),
            (a, b) -> false,
            entry -> true,
            entry -> cost,
            entry -> 1,
            ticket);
        ticket.assertUsedOnce();
        assertSame(
            "A",
            result.getPicked()
                .get());
        return result;
    }

    private static void assertStopped(EnchantmentBudget before, List<String> selected) {
        EnchantmentBudgetDraw<String> result = draw(
            before,
            selected,
            singletonList("D"),
            (a, b) -> unexpectedLookup(),
            entry -> unexpectedLookup(),
            entry -> unexpectedLookup(),
            entry -> unexpectedLookup(),
            NO_TICKET);
        assertFalse(
            result.getPicked()
                .isPresent());
        assertSame(before, result.getBudget());
    }

    private static <T> T unexpectedLookup() {
        throw new AssertionError("Unexpected candidate lookup");
    }

    private static void assertBudget(EnchantmentBudget budget, long remaining, int count, boolean stopped) {
        assertEquals(remaining, budget.getRemaining());
        assertEquals(count, budget.getEntryCount());
        assertEquals(stopped, budget.isStopped());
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
