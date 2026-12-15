package com.github.limingzxc.mitenewera.item.enchanting;

import static java.util.Arrays.asList;
import static java.util.Collections.singletonList;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.Collections;
import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.LongUnaryOperator;

import org.junit.Test;
import org.junit.runner.JUnitCore;

import com.github.limingzxc.mitenewera.item.enchant.EnchantPaymentRules.Decision;
import com.github.limingzxc.mitenewera.item.enchant.EnchantPaymentRules.Outcome;
import com.github.limingzxc.mitenewera.item.enchanting.EnchantmentCheckout.DrawDecision;
import com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.ItemKind;
import com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.Quotes;
import com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.TableType;

/** G02-34 / ADV-002 and ADV-003. One quoted tier, actual sequence and raw XP request. */
public class EnchantmentDrawCheckoutTest {

    private static final Entry A = new Entry(4, 2);
    private static final Entry B = new Entry(6, 3);
    private static final Entry C = new Entry(8, 4);
    private static final Entry D = new Entry(1, 1);
    private static final Entry INAPPLICABLE = new Entry(1, 7);
    private static final BiPredicate<Entry, Entry> NO_CONFLICTS = (picked, candidate) -> false;

    private final EnchantmentCheckout checkout = offers(ItemKind.REGULAR, 40);

    public static void main(String[] args) {
        JUnitCore.main(args.length == 0 ? new String[] { EnchantmentDrawCheckoutTest.class.getName() } : args);
    }

    @Test
    public void invalidTiersSkipDrawing() {
        assertSkipped(checkout, 0);
        assertSkipped(checkout, 4);
    }

    @Test
    public void zeroQuotesAndSpecialItemsSkipDrawing() {
        for (int tier = 1; tier <= 3; tier++) {
            assertSkipped(offers(ItemKind.REGULAR, 0), tier);
            assertSkipped(offers(ItemKind.WATER_BOTTLE, 40), tier);
            assertSkipped(offers(ItemKind.UNENCHANTED_GOLDEN_APPLE, 40), tier);
        }
    }

    @Test
    public void emptyPoolKeepsBudgetAndRequestsNothing() {
        DrawDecision<Entry> result = draw(2, 2500, 0.1, Collections.emptyList(), NO_CONFLICTS);
        assertSequence(result, 20);
        assertPayment(result, Outcome.NO_ENCHANTMENTS, 2500, 0);
    }

    @Test
    public void noEligibleCandidateAlsoRefusesPayment() {
        DrawDecision<Entry> result = draw(2, 2500, 0.1, asList(INAPPLICABLE, new Entry(21, 1)), NO_CONFLICTS);
        assertSequence(result, 20);
        assertPayment(result, Outcome.NO_ENCHANTMENTS, 2500, 0);
    }

    @Test
    public void oneXpShortRefusesPayment() {
        // No assumption about host ticket consumption on an unaffordable offer.
        for (List<Entry> pool : asList(singletonList(A), Collections.<Entry>emptyList())) {
            DrawDecision<Entry> result = checkout
                .drawRegular(1, 1499, 0, pool, NO_CONFLICTS, e -> true, e -> e.difficulty, e -> e.weight, bound -> 0)
                .get();
            assertPayment(result, Outcome.INSUFFICIENT_RAW_XP, 1500, 0);
        }
    }

    @Test
    public void exactBalancePaysTheQuoteOnce() {
        Entry exact = new Entry(11, 1);
        DrawDecision<Entry> result = draw(1, 1500, 0, singletonList(exact), NO_CONFLICTS, 1, 0);
        assertSequence(result, -5, exact);
        assertPayment(result, Outcome.ENCHANT_ITEM, 1500, -1500);
    }

    @Test
    public void weightedPicksExcludeConflictsWithEitherPick() {
        List<Entry> pool = asList(A, B, C, D);
        BiPredicate<Entry, Entry> conflicts = (x, y) -> (x == B && y == C) || (x == D && y == A);
        DrawDecision<Entry> result = draw(3, 4000, 0.5, pool, conflicts, 10, 2, 3, 2);
        assertSequence(result, 23, B, D);
        assertPayment(result, Outcome.ENCHANT_ITEM, 4000, -4000);
        assertEquals(asList(A, B, C, D), pool);
    }

    @Test
    public void fourLeftStopsWithAnotherCandidateAvailable() {
        Entry first = new Entry(11, 1);
        DrawDecision<Entry> result = draw(2, 2500, 0.1, asList(first, D), NO_CONFLICTS, 2, 0);
        assertSequence(result, 4, first);
        assertPayment(result, Outcome.ENCHANT_ITEM, 2500, -2500);
    }

    @Test
    public void fiveLeftAllowsAnotherExactFit() {
        Entry first = new Entry(10, 1);
        Entry exact = new Entry(5, 1);
        List<Entry> pool = asList(first, new Entry(6, 1), exact);
        DrawDecision<Entry> result = draw(2, 2500, 0.1, pool, NO_CONFLICTS, 3, 0, 1, 0);
        assertSequence(result, -5, first, exact);
        assertPayment(result, Outcome.ENCHANT_ITEM, 2500, -2500);
    }

    @Test
    public void threePicksStopWithBudgetToSpare() {
        DrawDecision<Entry> result = draw(3, 5100, 0.5, asList(A, B, C, D), NO_CONFLICTS, 10, 2, 7, 2, 3, 1);
        assertSequence(result, 7, B, C, A);
        assertPayment(result, Outcome.ENCHANT_ITEM, 4000, -4000);
    }

    @Test
    public void eachTierUsesItsOwnQuoteForBudgetAndCost() {
        Quotes quotes = checkout.getQuotes();
        assertEquals(15, quotes.getFirst());
        assertEquals(25, quotes.getSecond());
        assertEquals(40, quotes.getThird());
        int[] budgets = { 18, 30, 48 };
        int[] costs = { 1500, 2500, 4000 };
        for (int i = 0; i < budgets.length; i++) {
            Entry exact = new Entry(budgets[i], 1);
            List<Entry> pool = asList(new Entry(budgets[i] + 1, 1), exact);
            DrawDecision<Entry> result = draw(i + 1, 5000, 0.9, pool, NO_CONFLICTS, 1, 0);
            assertSequence(result, -5, exact);
            assertPayment(result, Outcome.ENCHANT_ITEM, costs[i], -costs[i]);
            assertSame(quotes, checkout.getQuotes());
        }
    }

    private static EnchantmentCheckout offers(ItemKind kind, int enchantability) {
        return new EnchantmentCheckout(9, TableType.OTHER, kind, enchantability, 0.05, -0.05);
    }

    private static void assertSkipped(EnchantmentCheckout offers, int tier) {
        assertFalse(
            offers
                .drawRegular(
                    tier,
                    5000,
                    Double.NaN,
                    singletonList(A),
                    NO_CONFLICTS,
                    e -> true,
                    e -> 1,
                    e -> 1,
                    new Tickets())
                .isPresent());
    }

    private DrawDecision<Entry> draw(int tier, int rawXp, double roll, List<Entry> pool,
        BiPredicate<Entry, Entry> conflicts, long... boundsAndTickets) {
        Tickets tickets = new Tickets(boundsAndTickets);
        DrawDecision<Entry> result = checkout
            .drawRegular(
                tier,
                rawXp,
                roll,
                pool,
                conflicts,
                e -> e != INAPPLICABLE,
                e -> e.difficulty,
                e -> e.weight,
                tickets)
            .get();
        assertEquals("Unused tickets", boundsAndTickets.length, tickets.index);
        return result;
    }

    private static void assertSequence(DrawDecision<Entry> result, long remaining, Entry... selected) {
        EnchantmentSequence<Entry> sequence = result.getSequence();
        assertEquals(asList(selected), sequence.getSelected());
        assertEquals(
            selected.length,
            sequence.getBudget()
                .getEntryCount());
        assertEquals(
            remaining,
            sequence.getBudget()
                .getRemaining());
    }

    private static void assertPayment(DrawDecision<Entry> result, Outcome outcome, int cost, int delta) {
        Decision payment = result.getPayment();
        assertEquals(outcome, payment.getOutcome());
        assertEquals(cost, payment.getRawXpCost());
        assertEquals(delta, payment.getRequestedRawXpDelta());
        assertSame(payment, result.getPayment());
    }

    private static final class Entry {

        private final int difficulty;
        private final int weight;

        private Entry(int difficulty, int weight) {
            this.difficulty = difficulty;
            this.weight = weight;
        }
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
    }
}
