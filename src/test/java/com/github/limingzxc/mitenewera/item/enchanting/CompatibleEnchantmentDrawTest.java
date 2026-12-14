package com.github.limingzxc.mitenewera.item.enchanting;

import static com.github.limingzxc.mitenewera.item.enchanting.CompatibleEnchantmentDraw.draw;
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
import java.util.function.BiPredicate;
import java.util.function.LongUnaryOperator;

import org.junit.Test;

import com.github.limingzxc.mitenewera.item.enchanting.EnchantmentCandidateDraw.Candidate;

/** G02-26 / ADV-003. All conflicts, candidate facts and tickets come from this fixture. */
public class CompatibleEnchantmentDrawTest {

    private static final BiPredicate<String, String> CONFLICTS = (selected,
        candidate) -> ("A".equals(selected) && "X".equals(candidate))
            || ("B".equals(selected) && "Y".equals(candidate));

    private static final LongUnaryOperator NO_DRAW = bound -> {
        throw new AssertionError("Unexpected ticket request with bound " + bound);
    };

    private final List<String> selected = asList("A", "B");
    private final List<String> remaining = asList("X", "L", "U", "M", "Y", "O", "R");

    private Candidate<String> candidateFor(String entry) {
        switch (entry) {
            case "L":
                return new Candidate<>(entry, true, 7, 2);
            case "M":
                return new Candidate<>(entry, true, 10, 3);
            case "R":
                return new Candidate<>(entry, true, 1, 1);
            case "U":
                return new Candidate<>(entry, false, 1, 20);
            case "O":
                return new Candidate<>(entry, true, 11, 30);
            default:
                throw new AssertionError("Unexpected candidate after conflict filtering: " + entry);
        }
    }

    @Test
    public void onlyEligibleSurvivorsOwnTickets() {
        String[] expected = { "L", "L", "M", "M", "M", "R" };
        for (int ticket = 0; ticket < expected.length; ticket++) {
            assertSame(expected[ticket], drawFromMixedPool(ticket).get());
        }
    }

    @Test
    public void drawsOnceAtExactRemainingBudget() {
        Ticket ticket = new Ticket(4, 3);
        Optional<String> result = draw(
            5,
            singletonList("A"),
            asList("X", "S"),
            CONFLICTS,
            entry -> new Candidate<>(entry, true, 5, 4),
            ticket);
        assertSame("S", result.get());
        assertEquals(1, ticket.calls);
    }

    @Test
    public void noSurvivorNeedsNoFactsOrTicket() {
        assertFalse(draw(10, selected, emptyList(), CONFLICTS, this::candidateFor, NO_DRAW).isPresent());
        assertFalse(draw(10, selected, asList("X", "Y"), CONFLICTS, this::candidateFor, NO_DRAW).isPresent());
    }

    @Test
    public void noEligibleSurvivorNeedsNoTicket() {
        assertFalse(draw(10, selected, asList("Y", "U", "O"), CONFLICTS, this::candidateFor, NO_DRAW).isPresent());
    }

    @Test
    public void rejectsInvalidTicketsWithoutRetry() {
        assertThrows(IllegalArgumentException.class, () -> drawFromMixedPool(-1));
        assertThrows(IllegalArgumentException.class, () -> drawFromMixedPool(6));
    }

    private Optional<String> drawFromMixedPool(long value) {
        List<String> picks = new ArrayList<>(selected);
        List<String> pool = new ArrayList<>(remaining);
        Ticket ticket = new Ticket(6, value);
        try {
            return draw(10, picks, pool, CONFLICTS, this::candidateFor, ticket);
        } finally {
            assertEquals(1, ticket.calls);
            assertUnchanged(selected, picks);
            assertUnchanged(remaining, pool);
        }
    }

    private static void assertUnchanged(List<String> before, List<String> after) {
        assertEquals(before.size(), after.size());
        for (int i = 0; i < before.size(); i++) {
            assertSame(before.get(i), after.get(i));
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
            calls++;
            assertEquals(expectedBound, bound);
            return value;
        }
    }
}
