package com.github.limingzxc.mitenewera.world.spawn;

import static com.github.limingzxc.mitenewera.world.spawn.UnderworldCandidateReplacementRules.replace;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

import java.util.function.IntUnaryOperator;

import org.junit.Test;
import org.junit.experimental.runners.Enclosed;
import org.junit.runner.JUnitCore;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;

/** F03-22 / WORLD-010. Each ticket represents one of six equally likely outcomes. */
@RunWith(Enclosed.class)
public class UnderworldCandidateReplacementRulesTest {

    public static void main(String[] args) {
        JUnitCore.main(UnderworldCandidateReplacementRulesTest.class.getName());
    }

    private static final class SingleTicket implements IntUnaryOperator {

        private final int ticket;
        private int draws;

        private SingleTicket(int ticket) {
            this.ticket = ticket;
        }

        @Override
        public int applyAsInt(int bound) {
            assertEquals(6, bound);
            draws++;
            assertEquals(1, draws);
            return ticket;
        }
    }

    @RunWith(Parameterized.class)
    public static class SixTickets {

        @Parameterized.Parameters(name = "ticket={0}")
        public static Object[] tickets() {
            return new Object[] { 0, 1, 2, 3, 4, 5 };
        }

        @Parameterized.Parameter
        public int ticket;

        @Test
        public void vampireBatBecomesGiantOnlyOnZero() {
            assertSingleDraw("VampireBat", ticket == 0 ? "GiantVampireBat" : "VampireBat");
        }

        @Test
        public void longdeadBecomesGuardOnlyOnZero() {
            assertSingleDraw("Longdead", ticket == 0 ? "Guard" : "Longdead");
        }

        private void assertSingleDraw(String candidate, String expected) {
            SingleTicket draw = new SingleTicket(ticket);
            assertEquals(expected, replace(candidate, draw));
            assertEquals(1, draw.draws);
        }
    }

    public static class Boundaries {

        private static final IntUnaryOperator NO_DRAW = bound -> {
            throw new AssertionError("Unexpected ticket request");
        };

        @Test
        public void otherCandidatesPassThroughWithoutDrawing() {
            for (String id : new String[] { "CaveSpider", "AncientBoneLord", "longdead", "CustomVampireBat" }) {
                assertSame(id, replace(id, NO_DRAW));
            }
        }

        @Test
        public void neitherReplacementCanTriggerAnotherDraw() {
            for (String id : new String[] { "VampireBat", "Longdead" }) {
                String result = replace(id, bound -> 0);
                assertSame(result, replace(result, NO_DRAW));
            }
        }

        @Test
        public void rejectsOutOfRangeTicketsWithoutRetrying() {
            assertInvalidTicket("VampireBat", -1);
            assertInvalidTicket("Longdead", 6);
        }

        private void assertInvalidTicket(String candidate, int ticket) {
            SingleTicket draw = new SingleTicket(ticket);
            assertThrows(IllegalArgumentException.class, () -> replace(candidate, draw));
            assertEquals(1, draw.draws);
        }

        @Test
        public void missingCandidateFailsBeforeDrawing() {
            assertThrows(NullPointerException.class, () -> replace(null, NO_DRAW));
        }

        @Test
        public void missingDrawFailsForAnEligibleCandidate() {
            assertThrows(NullPointerException.class, () -> replace("Longdead", null));
        }
    }
}
