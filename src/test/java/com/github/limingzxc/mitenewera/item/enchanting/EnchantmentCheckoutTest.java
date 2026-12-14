package com.github.limingzxc.mitenewera.item.enchanting;

import static com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.ItemKind.REGULAR;
import static com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.ItemKind.UNENCHANTED_GOLDEN_APPLE;
import static com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.ItemKind.WATER_BOTTLE;
import static com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.TableType.EMERALD;
import static com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.TableType.OTHER;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.Optional;

import org.junit.Test;

import com.github.limingzxc.mitenewera.item.enchant.EnchantPaymentRules.Decision;
import com.github.limingzxc.mitenewera.item.enchant.EnchantPaymentRules.Outcome;
import com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.ItemKind;
import com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.Quotes;

/** G02-10 / ADV-002 and ADV-003. Each selection starts from the displayed set, with no caller-supplied price. */
public class EnchantmentCheckoutTest {

    @Test
    public void eachTierUsesTheSameDisplayedQuotesEvenAfterReselection() {
        EnchantmentCheckout checkout = new EnchantmentCheckout(24, OTHER, REGULAR, 100, -0.1, 0.08);
        Quotes displayed = checkout.getQuotes();
        assertQuotes(displayed, 23, 75, 100);

        check(checkout.decide(3, 10000, false, true), 10000, Outcome.ENCHANT_ITEM, -10000);
        check(checkout.decide(1, 10000, false, true), 2300, Outcome.ENCHANT_ITEM, -2300);
        check(checkout.decide(2, 10000, false, true), 7500, Outcome.ENCHANT_ITEM, -7500);
        check(checkout.decide(1, 2300, false, true), 2300, Outcome.ENCHANT_ITEM, -2300);
        assertSame(displayed, checkout.getQuotes());
    }

    @Test
    public void interleavedOffersKeepTheirOwnOffsets() {
        EnchantmentCheckout first = new EnchantmentCheckout(24, OTHER, REGULAR, 100, -0.1, 0.08);
        EnchantmentCheckout second = new EnchantmentCheckout(24, OTHER, REGULAR, 100, 0.08, -0.1);
        assertQuotes(second.getQuotes(), 41, 57, 100);
        check(first.decide(1, 4100, false, true), 2300, Outcome.ENCHANT_ITEM, -2300);
        check(second.decide(1, 4100, false, true), 4100, Outcome.ENCHANT_ITEM, -4100);
        check(first.decide(2, 5700, false, true), 7500, Outcome.INSUFFICIENT_RAW_XP, 0);
        check(second.decide(2, 5700, false, true), 5700, Outcome.ENCHANT_ITEM, -5700);
    }

    @Test
    public void invalidTiersCannotFallBackToAnAvailableOffer() {
        EnchantmentCheckout checkout = new EnchantmentCheckout(1, OTHER, REGULAR, 5, 0, 0);
        for (int tier : new int[] { -1, 0, 4, Integer.MAX_VALUE }) {
            assertFalse(
                checkout.decide(tier, 700, false, true)
                    .isPresent());
            assertFalse(
                checkout.decide(tier, 0, true, true)
                    .isPresent());
        }
    }

    @Test
    public void zeroOffersNeverReachThePositiveQuotePaymentEntry() {
        for (int value : new int[] { 0, -1 }) {
            EnchantmentCheckout checkout = new EnchantmentCheckout(24, OTHER, REGULAR, value, 0, 0);
            assertQuotes(checkout.getQuotes(), 0, 0, 0);
            for (int tier = 1; tier <= 3; tier++) {
                assertFalse(
                    checkout.decide(tier, 10000, false, true)
                        .isPresent());
                assertFalse(
                    checkout.decide(tier, 0, true, true)
                        .isPresent());
            }
        }
    }

    @Test
    public void invalidFactsAreRejectedWhenQuoting() {
        assertThrows(IllegalArgumentException.class, () -> new EnchantmentCheckout(-1, OTHER, REGULAR, 1, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new EnchantmentCheckout(0, OTHER, null, 1, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new EnchantmentCheckout(0, OTHER, REGULAR, 1, 0, 0.1));
    }

    @Test
    public void balanceIsCheckedAgainstTheRoundedSecondOfferBeforeEmptyEntries() {
        EnchantmentCheckout checkout = new EnchantmentCheckout(1, OTHER, REGULAR, 5, 0, 0);
        assertQuotes(checkout.getQuotes(), 2, 5, 7);
        check(checkout.decide(2, 499, false, true), 500, Outcome.INSUFFICIENT_RAW_XP, 0);
        check(checkout.decide(2, 500, false, true), 500, Outcome.ENCHANT_ITEM, -500);
        check(checkout.decide(2, 499, false, false), 500, Outcome.INSUFFICIENT_RAW_XP, 0);
        check(checkout.decide(2, 500, false, false), 500, Outcome.NO_ENCHANTMENTS, 0);
    }

    @Test
    public void creativeOnlyBypassesBalance() {
        EnchantmentCheckout checkout = new EnchantmentCheckout(1, OTHER, REGULAR, 5, 0, 0);
        check(checkout.decide(2, 0, true, false), 500, Outcome.NO_ENCHANTMENTS, 0);
        check(checkout.decide(2, 0, true, true), 500, Outcome.ENCHANT_ITEM, -500);
    }

    @Test
    public void samePriceDoesNotMakeAnOrdinaryItemSpecial() {
        EnchantmentCheckout checkout = new EnchantmentCheckout(1, OTHER, REGULAR, 5, 0, 0);
        check(checkout.decide(1, 200, false, true), 200, Outcome.ENCHANT_ITEM, -200);
        check(checkout.decide(1, 200, false, false), 200, Outcome.NO_ENCHANTMENTS, 0);
    }

    @Test
    public void waterBottleUsesTheExperienceBottleBranch() {
        checkSpecial(WATER_BOTTLE, Outcome.EXPERIENCE_BOTTLE);
    }

    @Test
    public void unenchantedGoldenAppleUsesTheEnchantedAppleBranch() {
        checkSpecial(UNENCHANTED_GOLDEN_APPLE, Outcome.ENCHANTED_GOLDEN_APPLE);
    }

    private static void checkSpecial(ItemKind item, Outcome success) {
        EnchantmentCheckout checkout = new EnchantmentCheckout(0, EMERALD, item, 0, 0, 0);
        assertQuotes(checkout.getQuotes(), 2, 2, 2);
        for (int tier = 1; tier <= 3; tier++) {
            check(checkout.decide(tier, 199, false, false), 200, Outcome.INSUFFICIENT_RAW_XP, 0);
            check(checkout.decide(tier, 200, false, false), 200, success, -200);
            check(checkout.decide(tier, 200, false, true), 200, success, -200);
            check(checkout.decide(tier, 0, true, false), 200, success, -200);
        }
    }

    private static void assertQuotes(Quotes quotes, int first, int second, int third) {
        assertEquals(first, quotes.getFirst());
        assertEquals(second, quotes.getSecond());
        assertEquals(third, quotes.getThird());
    }

    private static void check(Optional<Decision> result, int cost, Outcome outcome, int delta) {
        assertTrue("positive quote must produce a decision", result.isPresent());
        Decision decision = result.get();
        assertEquals(cost, decision.getRawXpCost());
        assertEquals(outcome, decision.getOutcome());
        assertEquals(delta, decision.getRequestedRawXpDelta());
    }
}
