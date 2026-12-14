package com.github.limingzxc.mitenewera.item.enchanting;

import static com.github.limingzxc.mitenewera.item.enchanting.EnchantmentBudget.start;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

/** G02-08 / ADV-003. All quotes, rolls and selected minimum difficulties are supplied directly. */
public class EnchantmentBudgetTest {

    @Test
    public void initialBudgetScalesTheQuoteAndTruncatesOnce() {
        assertBudget(15, 0, false, start(20, 0));
        assertBudget(17, 0, false, start(20, 0.25));
        assertBudget(20, 0, false, start(20, 0.5));
        assertBudget(23, 0, false, start(20, 0.875));
    }

    @Test
    public void rollJustBelowAnIntegerBoundaryDoesNotRoundUp() {
        assertBudget(19, 0, false, start(20, Math.nextDown(0.5)));
        assertBudget(24, 0, false, start(20, Math.nextDown(1.0)));
    }

    @Test
    public void minimumBudgetStillAllowsAnAffordableFirstEntry() {
        assertBudget(1, 0, false, start(0, 0.5));
        EnchantmentBudget initial = start(1, 0);
        assertBudget(1, 0, false, initial);
        assertBudget(-5, 1, true, initial.charge(1));
    }

    @Test
    public void largeQuoteDoesNotOverflowDuringScaling() {
        assertBudget(2_684_354_558L, 0, false, start(Integer.MAX_VALUE, Math.nextDown(1.0)));
    }

    @Test
    public void fourLeftStopsAndRejectsAnotherAffordableEntry() {
        EnchantmentBudget first = start(20, 0.5).charge(11);
        assertBudget(4, 1, true, first);
        assertThrows(IllegalStateException.class, () -> first.charge(1));
        assertBudget(4, 1, true, first);
    }

    @Test
    public void fiveLeftAllowsTheNextEntryEvenWhenItSpendsTheWholeBalance() {
        EnchantmentBudget first = start(20, 0.5).charge(10);
        assertBudget(5, 1, false, first);
        assertBudget(-5, 2, true, first.charge(5));
    }

    @Test
    public void thirdEntryIsChargedAndStopsWithBudgetToSpare() {
        EnchantmentBudget first = start(40, 0.5).charge(4);
        EnchantmentBudget second = first.charge(6);
        EnchantmentBudget third = second.charge(8);
        assertBudget(31, 1, false, first);
        assertBudget(20, 2, false, second);
        assertBudget(7, 3, true, third);
        assertThrows(IllegalStateException.class, () -> third.charge(1));
    }

    @Test
    public void secondEntryCanLeaveExactlyFiveButThirdMustStopAtFive() {
        EnchantmentBudget second = start(25, 0.5).charge(5)
            .charge(5);
        assertBudget(5, 2, false, second);
        assertBudget(0, 3, true, second.charge(0));
        EnchantmentBudget third = start(35, 0.5).charge(5)
            .charge(5)
            .charge(5);
        assertBudget(5, 3, true, third);
    }

    @Test
    public void rejectsNegativeQuotesAndInvalidRolls() {
        assertThrows(IllegalArgumentException.class, () -> start(-1, 0.5));
        for (double roll : new double[] { -Double.MIN_VALUE, 1, Double.NaN, Double.NEGATIVE_INFINITY,
            Double.POSITIVE_INFINITY }) {
            assertThrows(IllegalArgumentException.class, () -> start(20, roll));
        }
    }

    @Test
    public void rejectsNegativeOrUnaffordableDifficultyAgainstTheCurrentBalance() {
        EnchantmentBudget first = start(20, 0.5).charge(10);
        assertThrows(IllegalArgumentException.class, () -> first.charge(-1));
        assertThrows(IllegalArgumentException.class, () -> first.charge(6));
        assertBudget(5, 1, false, first);
    }

    private static void assertBudget(long remaining, int count, boolean stopped, EnchantmentBudget budget) {
        assertEquals("remaining", remaining, budget.getRemaining());
        assertEquals("entries", count, budget.getEntryCount());
        assertEquals("stopped", stopped, budget.isStopped());
    }
}
