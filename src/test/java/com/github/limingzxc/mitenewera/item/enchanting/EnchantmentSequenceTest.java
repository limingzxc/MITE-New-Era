package com.github.limingzxc.mitenewera.item.enchanting;

import static com.github.limingzxc.mitenewera.item.enchanting.EnchantmentBudget.start;
import static com.github.limingzxc.mitenewera.item.enchanting.EnchantmentSequence.draw;
import static java.util.Arrays.asList;
import static java.util.Collections.emptyList;
import static java.util.Collections.singletonList;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongUnaryOperator;

import org.junit.Test;
import org.junit.runner.JUnitCore;

/** G02-30 / ADV-003. Fixed candidate facts and an exact script of (bound, ticket) pairs. */
public class EnchantmentSequenceTest {

    /** Running the standalone fixture without arguments must still exercise this sequence. */
    public static void main(String[] args) {
        JUnitCore.main(args.length == 0 ? new String[] { EnchantmentSequenceTest.class.getName() } : args);
    }

    @Test
    public void emptyOrIneligiblePoolTakesNoTicketAndKeepsInitialBudget() {
        EnchantmentBudget initial = start(20, 0.5);
        for (List<String> pool : asList(Collections.<String>emptyList(), asList("inapplicable", "expensive"))) {
            Tickets tickets = new Tickets();
            EnchantmentSequence<String> result = draw(
                initial,
                pool,
                (a, b) -> false,
                e -> !"inapplicable".equals(e),
                e -> "expensive".equals(e) ? 21 : 1,
                e -> 1,
                tickets);
            tickets.assertResult(result, emptyList(), 20);
            assertSame(initial, result.getBudget());
        }
    }

    @Test
    public void initialFourCanFundOnePick() {
        Tickets tickets = new Tickets(1, 0);
        EnchantmentSequence<String> result = draw(
            start(4, 0.5),
            singletonList("A"),
            (a, b) -> false,
            e -> true,
            e -> 4,
            e -> 1,
            tickets);
        tickets.assertResult(result, singletonList("A"), -5);
    }

    @Test
    public void conflictsWithBothEarlierPicksEmptyThePoolWithoutAThirdTicket() {
        Tickets tickets = new Tickets(4, 0, 2, 0);
        EnchantmentSequence<String> result = draw(
            start(40, 0.5),
            asList("A", "X", "B", "Y"),
            (a, b) -> ("A".equals(a) && "X".equals(b)) || ("B".equals(a) && "Y".equals(b)),
            e -> true,
            e -> "A".equals(e) ? 4 : 6,
            e -> 1,
            tickets);
        tickets.assertResult(result, asList("A", "B"), 20);
    }

    @Test
    public void fourLeftStopsBeforeAnyFurtherLookup() {
        Tickets tickets = new Tickets(2, 0);
        EnchantmentSequence<String> result = draw(
            start(20, 0.5),
            asList("A", "B"),
            (a, b) -> {
                throw new AssertionError("Unexpected conflict check after stopping");
            },
            e -> true,
            e -> "A".equals(e) ? 11 : 1,
            e -> 1,
            tickets);
        tickets.assertResult(result, singletonList("A"), 4);
    }

    @Test
    public void fiveLeftExcludesSixButAllowsAnExactFit() {
        Tickets tickets = new Tickets(3, 0, 1, 0);
        EnchantmentSequence<Integer> result = draw(
            start(20, 0.5),
            asList(10, 6, 5),
            (a, b) -> false,
            e -> true,
            e -> e,
            e -> 1,
            tickets);
        tickets.assertResult(result, asList(10, 5), -5);
    }

    @Test
    public void threeWeightedPicksKeepDrawOrderAndLeaveInputsUntouched() {
        EnchantmentBudget initial = start(40, 0.5);
        List<String> pool = new ArrayList<>(asList("A", "B", "C", "D"));
        Map<String, Integer> weights = new HashMap<>();
        weights.put("A", 2);
        weights.put("B", 3);
        weights.put("C", 4);
        weights.put("D", 1);
        Tickets tickets = new Tickets(10, 2, 7, 2, 3, 1);
        EnchantmentSequence<String> result = draw(
            initial,
            pool,
            (a, b) -> false,
            e -> true,
            e -> 2 * weights.get(e),
            weights::get,
            tickets);
        tickets.assertResult(result, asList("B", "C", "A"), 7);
        assertEquals(asList("A", "B", "C", "D"), pool);
        assertEquals(40, initial.getRemaining());
        assertEquals(0, initial.getEntryCount());
    }

    @Test
    public void onlyThePickedIdentityLeavesThePool() {
        String left = new String("same");
        String right = new String("same");
        List<String> pool = asList(left, right);
        Tickets tickets = new Tickets(2, 1, 1, 0);
        EnchantmentSequence<String> result = draw(
            start(40, 0.5),
            pool,
            (a, b) -> false,
            e -> true,
            e -> e == left ? 3 : 7,
            e -> 1,
            tickets);
        tickets.assertResult(result, asList(right, left), 20);
        List<String> selected = result.getSelected();
        assertSame(right, selected.get(0));
        assertSame(left, selected.get(1));
        assertSame(left, pool.get(0));
        assertSame(right, pool.get(1));
        assertThrows(UnsupportedOperationException.class, selected::clear);
    }

    @Test
    public void invalidSecondTicketDoesNotRetryOrMutateInputs() {
        EnchantmentBudget initial = start(40, 0.5);
        List<String> pool = new ArrayList<>(asList("A", "B"));
        Tickets tickets = new Tickets(2, 0, 1, 1);
        assertThrows(
            IllegalArgumentException.class,
            () -> draw(initial, pool, (a, b) -> false, e -> true, e -> 3, e -> 1, tickets));
        tickets.assertExhausted();
        assertEquals(asList("A", "B"), pool);
        assertEquals(40, initial.getRemaining());
        assertEquals(0, initial.getEntryCount());
    }

    @Test
    public void repeatedReferenceIsRejectedBeforeDrawing() {
        List<String> pool = asList("A", "A");
        assertThrows(
            IllegalArgumentException.class,
            () -> draw(start(40, 0.5), pool, (a, b) -> false, e -> true, e -> 3, e -> 1, new Tickets()));
    }

    @Test
    public void alreadyChargedBudgetIsRejectedBeforeDrawing() {
        EnchantmentBudget charged = start(40, 0.5).charge(4);
        assertThrows(
            IllegalArgumentException.class,
            () -> draw(charged, singletonList("A"), (a, b) -> false, e -> true, e -> 3, e -> 1, new Tickets()));
    }

    private static final class Tickets implements LongUnaryOperator {

        private final long[] script;
        private int index;

        private Tickets(long... script) {
            this.script = script;
        }

        @Override
        public long applyAsLong(long bound) {
            assertTrue("Unexpected ticket request", index < script.length);
            assertEquals(script[index++], bound);
            return script[index++];
        }

        private void assertExhausted() {
            assertEquals(script.length, index);
        }

        private <T> void assertResult(EnchantmentSequence<T> result, List<T> expected, long remaining) {
            assertExhausted();
            assertEquals(expected, result.getSelected());
            EnchantmentBudget budget = result.getBudget();
            assertEquals(remaining, budget.getRemaining());
            assertEquals(expected.size(), budget.getEntryCount());
        }
    }
}
