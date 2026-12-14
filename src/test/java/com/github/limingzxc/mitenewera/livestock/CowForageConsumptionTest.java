package com.github.limingzxc.mitenewera.livestock;

import static com.github.limingzxc.mitenewera.livestock.CowForageConsumption.requestsDestruction;
import static com.github.limingzxc.mitenewera.livestock.LivestockForageBlock.GRASS;
import static com.github.limingzxc.mitenewera.livestock.LivestockForageBlock.OTHER;
import static com.github.limingzxc.mitenewera.livestock.LivestockForageBlock.PLANT_YELLOW;
import static com.github.limingzxc.mitenewera.livestock.LivestockForageBlock.TALL_GRASS;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.function.IntUnaryOperator;

import org.junit.Test;

public class CowForageConsumptionTest {

    private static final IntUnaryOperator NO_DRAW = bound -> {
        throw new AssertionError("Ineligible forage consumed a draw");
    };

    @Test
    public void tallGrassHasOneWinningTicket() {
        checkAllTickets(TALL_GRASS);
    }

    @Test
    public void yellowPlantHasOneWinningTicket() {
        checkAllTickets(PLANT_YELLOW);
    }

    private static void checkAllTickets(LivestockForageBlock block) {
        for (int ticket = 0; ticket < 100; ticket++) {
            Ticket draw = new Ticket(ticket);
            boolean requested = requestsDestruction(block, 1.75, 0, 0, 0, draw);
            assertEquals("ticket " + ticket, ticket == 0, requested);
            assertEquals(1, draw.calls);
        }
    }

    @Test
    public void grassBlocksAndOtherBlocksNeverDraw() {
        assertFalse(requestsDestruction(GRASS, 1.75, 0, 0, 0, NO_DRAW));
        assertFalse(requestsDestruction(OTHER, 1.75, 0, 0, 0, NO_DRAW));
    }

    @Test
    public void horizontalCornersAllowOneDraw() {
        for (int dx : new int[] { -1, 1 }) {
            for (int dz : new int[] { -1, 1 }) {
                checkWinningDraw(PLANT_YELLOW, 1.75, dx, 0, dz);
            }
        }
    }

    @Test
    public void outsideEitherHorizontalAxisNeverDraws() {
        for (int outside : new int[] { -2, 2 }) {
            assertFalse(requestsDestruction(TALL_GRASS, 1.75, outside, 0, 0, NO_DRAW));
            assertFalse(requestsDestruction(PLANT_YELLOW, 1.75, 0, 0, outside, NO_DRAW));
        }
    }

    @Test
    public void verticalLimitsIncludeMinusOneAndFlooredHeight() {
        assertFalse(requestsDestruction(TALL_GRASS, 1.75, 0, -2, 0, NO_DRAW));
        checkWinningDraw(TALL_GRASS, 1.75, 0, -1, 0);
        checkWinningDraw(PLANT_YELLOW, 1.75, 0, 1, 0);
        assertFalse(requestsDestruction(PLANT_YELLOW, 1.75, 0, 2, 0, NO_DRAW));
        assertFalse(requestsDestruction(TALL_GRASS, Math.nextDown(2.0), 0, 2, 0, NO_DRAW));
        checkWinningDraw(TALL_GRASS, 2.0, 0, 2, 0);
    }

    private static void checkWinningDraw(LivestockForageBlock block, double height, int dx, int dy, int dz) {
        Ticket draw = new Ticket(0);
        assertTrue(requestsDestruction(block, height, dx, dy, dz, draw));
        assertEquals(1, draw.calls);
    }

    @Test
    public void invalidHeightFailsBeforeDrawing() {
        for (double height : new double[] { -0.1, Double.NaN, Double.POSITIVE_INFINITY }) {
            assertThrows(
                IllegalArgumentException.class,
                () -> requestsDestruction(TALL_GRASS, height, 0, 0, 0, NO_DRAW));
        }
    }

    @Test
    public void invalidTicketFailsWithoutRetry() {
        for (int ticket : new int[] { -1, 100 }) {
            Ticket draw = new Ticket(ticket);
            assertThrows(IllegalArgumentException.class, () -> requestsDestruction(PLANT_YELLOW, 1.75, 0, 0, 0, draw));
            assertEquals(1, draw.calls);
        }
    }

    private static final class Ticket implements IntUnaryOperator {

        private final int value;
        private int calls;

        private Ticket(int value) {
            this.value = value;
        }

        @Override
        public int applyAsInt(int bound) {
            assertEquals(100, bound);
            calls++;
            return value;
        }
    }
}
