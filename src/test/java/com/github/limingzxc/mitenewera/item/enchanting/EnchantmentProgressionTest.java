package com.github.limingzxc.mitenewera.item.enchanting;

import static com.github.limingzxc.mitenewera.item.enchanting.EnchantmentProgression.projectNonCreative;
import static com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.ItemKind.REGULAR;
import static com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.ItemKind.UNENCHANTED_GOLDEN_APPLE;
import static com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.ItemKind.WATER_BOTTLE;
import static com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.TableType.OTHER;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

import com.github.limingzxc.mitenewera.item.enchant.EnchantPaymentRules.Decision;
import com.github.limingzxc.mitenewera.item.enchant.EnchantPaymentRules.Outcome;
import com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.ItemKind;
import com.github.limingzxc.mitenewera.player.progression.ProgressionRules.ExperienceChange;

public class EnchantmentProgressionTest {

    // P = E = 4 with zero offsets gives offers 1, 3, 4.
    private final EnchantmentCheckout regular = new EnchantmentCheckout(0, OTHER, REGULAR, 4, 0, 0);

    @Test
    public void invalidTiersAndZeroQuotesHaveNoPaymentOrChange() {
        EnchantmentCheckout zero = new EnchantmentCheckout(0, OTHER, REGULAR, 0, 0, 0);
        for (int tier : new int[] { 0, 4 }) {
            assertNoOffer(projectNonCreative(regular, tier, 400, true, Float.NaN, 8, 8));
        }
        assertNoOffer(projectNonCreative(zero, 1, 400, true, Float.NaN, 8, 8));
    }

    @Test
    public void emptyOrdinaryRollAtFullBalanceSkipsProgression() {
        EnchantmentProgression result = projectNonCreative(regular, 2, 300, false, Float.NaN, 8, 8);
        assertPayment(result, Outcome.NO_ENCHANTMENTS, 300, 0);
        assertFalse(
            result.getChange()
                .isPresent());
    }

    @Test
    public void oneXpShortSkipsProgressionEvenWithEnchantments() {
        EnchantmentProgression result = projectNonCreative(regular, 2, 299, true, Float.NaN, 8, 8);
        assertPayment(result, Outcome.INSUFFICIENT_RAW_XP, 300, 0);
        assertFalse(
            result.getChange()
                .isPresent());
    }

    @Test
    public void successfulDebitReachesTheFiniteHealthCheck() {
        assertThrows(IllegalArgumentException.class, () -> projectNonCreative(regular, 2, 300, true, Float.NaN, 8, 8));
    }

    @Test
    public void exactBalanceSpendsRawXpAndPreservesValuesBelowTheNewCap() {
        EnchantmentProgression result = projectNonCreative(regular, 2, 300, true, 3.5f, 5, 2);
        assertPayment(result, Outcome.ENCHANT_ITEM, 300, -300);
        ExperienceChange change = result.getChange()
            .get();
        assertEquals(300, change.getOldRawXp());
        assertEquals(0, change.getRawXp());
        assertEquals(6, change.getOldLevel());
        assertEquals(0, change.getLevel());
        assertEquals(3.5f, change.getHealth(), 0.0f);
        assertEquals(5, change.getSatiation());
        assertEquals(2, change.getNutrition());
    }

    @Test
    public void oneXpAcrossTheLevelFiveThresholdChangesAllThreeLimits() {
        ExperienceChange below = projectNonCreative(regular, 1, 299, true, 8, 8, 8).getChange()
            .get();
        assertEquals(199, below.getRawXp());
        assertEquals(6, below.getOldLevel());
        assertEquals(4, below.getLevel());
        assertEquals(8, below.getOldCapacity());
        assertCapped(below, 6);

        ExperienceChange at = projectNonCreative(regular, 1, 300, true, 8, 8, 8).getChange()
            .get();
        assertEquals(200, at.getRawXp());
        assertEquals(5, at.getLevel());
        assertCapped(at, 8);
    }

    @Test
    public void specialItemsProjectTheirOwnOutcomeWithoutOrdinaryEnchantments() {
        checkSpecial(WATER_BOTTLE, Outcome.EXPERIENCE_BOTTLE);
        checkSpecial(UNENCHANTED_GOLDEN_APPLE, Outcome.ENCHANTED_GOLDEN_APPLE);
    }

    @Test
    public void repeatedReadsReturnTheSameSingleDebit() {
        EnchantmentProgression result = projectNonCreative(regular, 3, 1050, true, 10, 9, 8);
        Decision payment = result.getPayment()
            .get();
        ExperienceChange change = result.getChange()
            .get();
        assertPayment(result, Outcome.ENCHANT_ITEM, 400, -400);
        assertSame(
            payment,
            result.getPayment()
                .get());
        assertSame(
            change,
            result.getChange()
                .get());
        assertEquals(1050, change.getOldRawXp());
        assertEquals(650, change.getRawXp());
        assertEquals(10, change.getLevel());
    }

    private static void checkSpecial(ItemKind item, Outcome outcome) {
        EnchantmentCheckout checkout = new EnchantmentCheckout(0, OTHER, item, 0, 0, 0);
        EnchantmentProgression shortfall = projectNonCreative(checkout, 3, 199, false, Float.NaN, 6, 6);
        assertPayment(shortfall, Outcome.INSUFFICIENT_RAW_XP, 200, 0);
        assertFalse(
            shortfall.getChange()
                .isPresent());

        EnchantmentProgression paid = projectNonCreative(checkout, 3, 200, false, 8, 8, 8);
        assertPayment(paid, outcome, 200, -200);
        ExperienceChange change = paid.getChange()
            .get();
        assertEquals(200, change.getOldRawXp());
        assertEquals(0, change.getRawXp());
        assertCapped(change, 6);
    }

    private static void assertNoOffer(EnchantmentProgression result) {
        assertFalse(
            result.getPayment()
                .isPresent());
        assertFalse(
            result.getChange()
                .isPresent());
    }

    private static void assertPayment(EnchantmentProgression result, Outcome outcome, int cost, int delta) {
        Decision payment = result.getPayment()
            .get();
        assertEquals(outcome, payment.getOutcome());
        assertEquals(cost, payment.getRawXpCost());
        assertEquals(delta, payment.getRequestedRawXpDelta());
    }

    private static void assertCapped(ExperienceChange change, int cap) {
        assertEquals(cap, change.getCapacity());
        assertEquals(cap, change.getHealth(), 0.0f);
        assertEquals(cap, change.getSatiation());
        assertEquals(cap, change.getNutrition());
    }
}
