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

import org.junit.Test;
import org.junit.runner.JUnitCore;

import com.github.limingzxc.mitenewera.item.enchant.EnchantPaymentRules.Decision;
import com.github.limingzxc.mitenewera.item.enchant.EnchantPaymentRules.Outcome;
import com.github.limingzxc.mitenewera.item.enchanting.EnchantmentCheckout.BookDecision;
import com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.ItemKind;
import com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.Quotes;
import com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.TableType;

/** G02-37 / ADV-002 and ADV-003. One ordinary book, one quoted price and at most one conversion. */
public class BookEnchantmentCheckoutTest {

    private static final Entry A = new Entry(2, 4, 2);
    private static final Entry B = new Entry(5, 8, 3);
    private static final Entry C = new Entry(1, 6, 4);
    private static final Entry D = new Entry(3, 2, 1);
    private static final Entry INAPPLICABLE = new Entry(1, 1, 7);
    private static final BiPredicate<Entry, Entry> NO_CONFLICTS = (picked, candidate) -> false;

    private final EnchantmentCheckout checkout = offers(ItemKind.REGULAR, 48);

    public static void main(String[] args) {
        JUnitCore.main(args.length == 0 ? new String[] { BookEnchantmentCheckoutTest.class.getName() } : args);
    }

    @Test
    public void invalidTiersSkipTheBookDraw() {
        assertSkipped(checkout, 0);
        assertSkipped(checkout, 4);
    }

    @Test
    public void zeroQuotesSkipTheBookDraw() {
        EnchantmentCheckout zero = offers(ItemKind.REGULAR, 0);
        for (int tier = 1; tier <= 3; tier++) {
            assertSkipped(zero, tier);
        }
    }

    @Test
    public void specialItemsCannotRequestABook() {
        for (ItemKind kind : asList(ItemKind.WATER_BOTTLE, ItemKind.UNENCHANTED_GOLDEN_APPLE)) {
            EnchantmentCheckout special = offers(kind, 48);
            Quotes quotes = special.getQuotes();
            assertEquals(2, quotes.getFirst());
            assertEquals(2, quotes.getSecond());
            assertEquals(2, quotes.getThird());
            for (int tier = 1; tier <= 3; tier++) {
                assertSkipped(special, tier);
            }
        }
    }

    @Test
    public void emptyPoolRefusesConversionAndPayment() {
        BookDecision<Entry> result = draw(2, 3500, 0.25, Collections.emptyList(), NO_CONFLICTS, new Tickets());
        assertRejected(result, Outcome.NO_ENCHANTMENTS, 3500);
    }

    @Test
    public void ineligiblePoolAlsoProducesNoRequest() {
        List<Entry> pool = asList(INAPPLICABLE, new Entry(1, 31, 1));
        BookDecision<Entry> result = draw(2, 3500, 0.25, pool, NO_CONFLICTS, new Tickets());
        assertRejected(result, Outcome.NO_ENCHANTMENTS, 3500);
    }

    @Test
    public void oneXpShortNeverExposesAConversion() {
        // Deliberately leave both ticket counts unspecified on insufficient XP.
        for (List<Entry> pool : asList(asList(A, B, C), Collections.<Entry>emptyList())) {
            BookDecision<Entry> result = checkout
                .drawBook(
                    3,
                    4799,
                    0.5,
                    pool,
                    NO_CONFLICTS,
                    e -> true,
                    e -> e.difficulty,
                    e -> e.weight,
                    bound -> 0,
                    size -> 0)
                .get();
            assertRejected(result, Outcome.INSUFFICIENT_RAW_XP, 4800);
        }
    }

    @Test
    public void exactBalancePaysOnceForASingleEntry() {
        Entry exact = new Entry(4, 9, 2);
        BookDecision<Entry> result = draw(1, 1300, 0, singletonList(exact), NO_CONFLICTS, new Tickets(2, 1));
        assertPaid(result, 1300, exact);
    }

    @Test
    public void eachTierFundsTheDrawAndSetsThePrice() {
        Quotes quotes = checkout.getQuotes();
        assertEquals(13, quotes.getFirst());
        assertEquals(35, quotes.getSecond());
        assertEquals(48, quotes.getThird());
        int[] budgets = { 14, 39, 54 };
        int[] costs = { 1300, 3500, 4800 };
        for (int i = 0; i < budgets.length; i++) {
            Entry exact = new Entry(3, budgets[i], 1);
            List<Entry> pool = asList(new Entry(2, budgets[i] + 1, 4), exact);
            BookDecision<Entry> result = draw(i + 1, 5000, 0.75, pool, NO_CONFLICTS, new Tickets(1, 0));
            assertPaid(result, costs[i], exact);
            assertSame(quotes, checkout.getQuotes());
        }
    }

    @Test
    public void onlyDrawnEntriesCanBeRetained() {
        BiPredicate<Entry, Entry> conflicts = (picked, candidate) -> picked == B && candidate == C;
        Tickets tickets = new Tickets(9, 2, 2, 1, 2, 1);
        BookDecision<Entry> result = draw(2, 3500, 0.25, asList(A, B, C), conflicts, tickets);
        assertPaid(result, 3500, A);
    }

    @Test
    public void threePicksYieldOneStableRequest() {
        List<Entry> pool = asList(A, B, C, D);
        Tickets tickets = new Tickets(10, 2, 7, 2, 3, 1, 3, 1);
        BookDecision<Entry> result = draw(3, 4800, 0.5, pool, NO_CONFLICTS, tickets);
        assertPaid(result, 4800, C);
        assertPaid(result, 4800, C);
        assertEquals(asList(A, B, C, D), pool);
    }

    @Test
    public void separateSelectionsDoNotChangeEarlierResults() {
        List<Entry> pool = asList(A, B);
        BookDecision<Entry> first = draw(2, 3500, 0.25, pool, NO_CONFLICTS, new Tickets(5, 0, 3, 0, 2, 0));
        assertPaid(first, 3500, A);
        BookDecision<Entry> second = draw(2, 3500, 0.25, pool, NO_CONFLICTS, new Tickets(5, 0, 3, 0, 2, 1));
        assertPaid(second, 3500, B);
        assertPaid(first, 3500, A);
    }

    private static EnchantmentCheckout offers(ItemKind kind, int enchantability) {
        return new EnchantmentCheckout(11, TableType.OTHER, kind, enchantability, -0.0625, 0.0625);
    }

    private static void assertSkipped(EnchantmentCheckout offers, int tier) {
        Tickets none = new Tickets();
        assertFalse(
            offers
                .drawBook(
                    tier,
                    5000,
                    Double.NaN,
                    singletonList(A),
                    NO_CONFLICTS,
                    e -> true,
                    e -> 1,
                    e -> 1,
                    none::weight,
                    none::index)
                .isPresent());
    }

    private BookDecision<Entry> draw(int tier, int rawXp, double roll, List<Entry> pool,
        BiPredicate<Entry, Entry> conflicts, Tickets tickets) {
        BookDecision<Entry> result = checkout
            .drawBook(
                tier,
                rawXp,
                roll,
                pool,
                conflicts,
                e -> e != INAPPLICABLE,
                e -> e.difficulty,
                e -> e.weight,
                tickets::weight,
                tickets::index)
            .get();
        assertEquals("Unused tickets", tickets.script.length, tickets.cursor);
        return result;
    }

    private static void assertRejected(BookDecision<Entry> result, Outcome outcome, int cost) {
        Decision payment = result.getPayment();
        assertEquals(outcome, payment.getOutcome());
        assertEquals(cost, payment.getRawXpCost());
        assertEquals(0, payment.getRequestedRawXpDelta());
        assertFalse(
            result.getConversionRequest()
                .isPresent());
        assertSame(payment, result.getPayment());
    }

    private static void assertPaid(BookDecision<Entry> result, int cost, Entry expected) {
        Decision payment = result.getPayment();
        assertEquals(Outcome.ENCHANT_ITEM, payment.getOutcome());
        assertEquals(cost, payment.getRawXpCost());
        assertEquals(-cost, payment.getRequestedRawXpDelta());
        BookEnchantmentSelection<Entry> request = result.getConversionRequest()
            .get();
        assertTrue(request.requestsEnchantedBook());
        Entry retained = request.getRetained()
            .get();
        assertSame(expected, retained);
        assertEquals(expected.level, retained.level);
        assertSame(payment, result.getPayment());
        assertSame(
            request,
            result.getConversionRequest()
                .get());
    }

    private static final class Entry {

        private final int level;
        private final int difficulty;
        private final int weight;

        private Entry(int level, int difficulty, int weight) {
            this.level = level;
            this.difficulty = difficulty;
            this.weight = weight;
        }
    }

    /** Bound/value pairs for each weighted pick, followed by one index pair only for multiple picks. */
    private static final class Tickets {

        private final int[] script;
        private int cursor;

        private Tickets(int... script) {
            this.script = script;
        }

        private long weight(long bound) {
            int weightEnd = script.length > 2 ? script.length - 2 : script.length;
            assertTrue("Unexpected weighted draw", cursor < weightEnd);
            assertEquals(script[cursor++], bound);
            return script[cursor++];
        }

        private int index(int size) {
            assertTrue("Unexpected book index", script.length >= 6);
            assertEquals(script.length - 2, cursor);
            assertEquals(script[cursor++], size);
            return script[cursor++];
        }
    }
}
