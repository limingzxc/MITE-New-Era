package com.github.limingzxc.mitenewera.item.enchanting;

import static com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.ItemKind.REGULAR;
import static com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.ItemKind.UNENCHANTED_GOLDEN_APPLE;
import static com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.ItemKind.WATER_BOTTLE;
import static com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.TableType.OTHER;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.Collections;
import java.util.Iterator;
import java.util.Optional;

import org.junit.Test;

import com.github.limingzxc.mitenewera.item.enchant.EnchantPaymentRules.Decision;
import com.github.limingzxc.mitenewera.item.enchant.EnchantPaymentRules.Outcome;
import com.github.limingzxc.mitenewera.item.enchanting.EnchantmentCheckout.BudgetedDecision;
import com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.ItemKind;
import com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.Quotes;

/** G02-15 / ADV-002 and ADV-003. The displayed offers are 15, 25 and 40. */
public class EnchantmentBudgetCheckoutTest {

    private final EnchantmentCheckout checkout = new EnchantmentCheckout(9, OTHER, REGULAR, 40, 0.05, -0.05);

    @Test
    public void invalidTiersDoNotReadEntries() {
        assertNoSelection(checkout, 0);
        assertNoSelection(checkout, 4);
    }

    @Test
    public void zeroQuotesDoNotStartEvenTheMinimumBudget() {
        EnchantmentCheckout zero = new EnchantmentCheckout(9, OTHER, REGULAR, 0, 0, 0);
        for (int tier = 1; tier <= 3; tier++) {
            assertNoSelection(zero, tier);
        }
    }

    @Test
    public void specialItemsCannotEnterRegularSelection() {
        for (ItemKind item : new ItemKind[] { WATER_BOTTLE, UNENCHANTED_GOLDEN_APPLE }) {
            assertNoSelection(new EnchantmentCheckout(9, OTHER, item, 40, 0, 0), 2);
        }
    }

    @Test
    public void emptySequenceKeepsTheBudgetAndRequestsNothing() {
        check(
            checkout.decideRegular(2, 2500, 0.1, Collections.emptyIterator()),
            0,
            20,
            false,
            2500,
            Outcome.NO_ENCHANTMENTS,
            0);
        check(
            checkout.decideRegular(2, 2499, 0.1, Collections.emptyIterator()),
            0,
            20,
            false,
            2500,
            Outcome.INSUFFICIENT_RAW_XP,
            0);
    }

    @Test
    public void fourLeftStopsAfterOneEntry() {
        check(checkout.decideRegular(2, 2500, 0.1, guarded(11)), 1, 4, true, 2500, Outcome.ENCHANT_ITEM, -2500);
    }

    @Test
    public void fiveLeftAllowsTheNextEntryBeforeStopping() {
        check(checkout.decideRegular(2, 2500, 0.1, guarded(10, 5)), 2, -5, true, 2500, Outcome.ENCHANT_ITEM, -2500);
    }

    @Test
    public void exhaustionWithFiveLeftStillPaysForTheEntry() {
        Iterator<Integer> one = Collections.singleton(10)
            .iterator();
        check(checkout.decideRegular(2, 2500, 0.1, one), 1, 5, false, 2500, Outcome.ENCHANT_ITEM, -2500);
    }

    @Test
    public void thirdEntryStopsEvenWithSevenLeft() {
        check(checkout.decideRegular(3, 4000, 0.5, guarded(4, 6, 8)), 3, 7, true, 4000, Outcome.ENCHANT_ITEM, -4000);
    }

    @Test
    public void firstOfferSetsThePriceEvenWhenTheRolledBudgetIsLower() {
        Quotes displayed = checkout.getQuotes();
        assertEquals(15, displayed.getFirst());
        assertEquals(25, displayed.getSecond());
        assertEquals(40, displayed.getThird());
        check(checkout.decideRegular(1, 1499, 0, guarded(2)), 1, 4, true, 1500, Outcome.INSUFFICIENT_RAW_XP, 0);
        check(checkout.decideRegular(1, 1500, 0, guarded(2)), 1, 4, true, 1500, Outcome.ENCHANT_ITEM, -1500);
        assertSame(displayed, checkout.getQuotes());
    }

    private static void assertNoSelection(EnchantmentCheckout offers, int tier) {
        assertFalse(
            offers.decideRegular(tier, 4000, 0.5, guarded())
                .isPresent());
    }

    // The caller has more candidates, but even probing past the permitted prefix is a test failure.
    private static Iterator<Integer> guarded(int... prefix) {
        return new Iterator<Integer>() {

            private int index;

            @Override
            public boolean hasNext() {
                assertTrue("probed after stop", index < prefix.length);
                return true;
            }

            @Override
            public Integer next() {
                assertTrue("read after stop", index < prefix.length);
                return prefix[index++];
            }
        };
    }

    private static void check(Optional<BudgetedDecision> result, int entries, long remaining, boolean stopped, int cost,
        Outcome outcome, int delta) {
        assertTrue(result.isPresent());
        BudgetedDecision selection = result.get();
        EnchantmentBudget budget = selection.getBudget();
        assertEquals(entries, budget.getEntryCount());
        assertEquals(remaining, budget.getRemaining());
        assertEquals(stopped, budget.isStopped());
        Decision payment = selection.getPayment();
        assertEquals(cost, payment.getRawXpCost());
        assertEquals(outcome, payment.getOutcome());
        assertEquals(delta, payment.getRequestedRawXpDelta());
    }
}
