package com.github.limingzxc.mitenewera.item.enchanting;

import static com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.ItemKind.REGULAR;
import static com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.TableType.OTHER;
import static java.util.Arrays.asList;
import static java.util.Collections.singletonList;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.LongUnaryOperator;

import org.junit.Test;

import com.github.limingzxc.mitenewera.item.enchant.EnchantPaymentRules.Decision;
import com.github.limingzxc.mitenewera.item.enchant.EnchantPaymentRules.Outcome;
import com.github.limingzxc.mitenewera.item.enchanting.EnchantmentCheckout.DrawDecision;
import com.github.limingzxc.mitenewera.item.enchanting.EnchantmentProgression.DrawProjection;
import com.github.limingzxc.mitenewera.player.progression.ProgressionRules.ExperienceChange;

/** G02-36 / ADV-002, ADV-003 and SURV-002..004. Each candidate is its own minimum difficulty. */
public class EnchantmentDrawProgressionTest {

    private static final LongUnaryOperator NO_TICKETS = bound -> {
        throw new AssertionError("Unexpected ticket request");
    };

    // Two shelves, P = E = 12 and zero offsets give quotes 4, 8 and 12.
    private final EnchantmentCheckout offers = new EnchantmentCheckout(2, OTHER, REGULAR, 12, 0, 0);

    @Test
    public void invalidTiersSkipTheDraw() {
        assertSkipped(offers, 0);
        assertSkipped(offers, 4);
    }

    @Test
    public void zeroQuotesSkipTheDraw() {
        EnchantmentCheckout zero = new EnchantmentCheckout(2, OTHER, REGULAR, 0, 0, 0);
        for (int tier = 1; tier <= 3; tier++) {
            assertSkipped(zero, tier);
        }
    }

    @Test
    public void emptySequenceKeepsRefusalWithoutGrowth() {
        DrawProjection<Integer> result = draw(offers, 2, 800, 0.5, singletonList(9), NO_TICKETS, Float.NaN, 8, 8).get();
        assertSequence(result, 8);
        assertPayment(result, Outcome.NO_ENCHANTMENTS, 800, 0);
        assertFalse(
            result.getChange()
                .isPresent());
    }

    @Test
    public void oneXpShortKeepsRefusalWithoutGrowth() {
        // Leave random consumption on insufficient XP unspecified.
        DrawProjection<Integer> result = draw(offers, 2, 799, 0.5, singletonList(8), bound -> 0, Float.NaN, 8, 8).get();
        assertPayment(result, Outcome.INSUFFICIENT_RAW_XP, 800, 0);
        assertFalse(
            result.getChange()
                .isPresent());
    }

    @Test
    public void exactBalancePreservesLowValues() {
        // Roll raises the budget to 9, but the quote stays at 8.
        DrawProjection<Integer> result = draw(offers, 2, 800, 0.75, singletonList(9), bound -> 0, 3.5f, 5, 2).get();
        assertSequence(result, -5, 9);
        assertPayment(result, Outcome.ENCHANT_ITEM, 800, -800);
        ExperienceChange change = result.getChange()
            .get();
        assertEquals(800, change.getOldRawXp());
        assertEquals(0, change.getRawXp());
        assertEquals(11, change.getOldLevel());
        assertEquals(0, change.getLevel());
        assertEquals(10, change.getOldCapacity());
        assertEquals(6, change.getCapacity());
        assertEquals(3.5f, change.getHealth(), 0.0f);
        assertEquals(5, change.getSatiation());
        assertEquals(2, change.getNutrition());
    }

    @Test
    public void oneXpSeparatesTwoCapacitySteps() {
        assertCapacityAfterDebit(599, 199, 4, 6);
        assertCapacityAfterDebit(600, 200, 5, 8);
    }

    @Test
    public void repeatedReadsKeepOneDrawAndOneDebit() {
        List<Long> bounds = new ArrayList<>();
        LongUnaryOperator tickets = bound -> {
            bounds.add(bound);
            return bound - 1;
        };
        DrawProjection<Integer> result = draw(offers, 3, 1850, 0.5, asList(1, 2), tickets, 12, 11, 9).get();
        DrawDecision<Integer> draw = result.getDraw();
        Decision payment = draw.getPayment();
        ExperienceChange change = result.getChange()
            .get();
        assertSequence(result, -1, 2, 1);
        assertPayment(result, Outcome.ENCHANT_ITEM, 1200, -1200);
        assertSame(draw, result.getDraw());
        assertSame(
            payment,
            result.getDraw()
                .getPayment());
        assertSame(
            change,
            result.getChange()
                .get());
        assertEquals(asList(2L, 1L), bounds);
        assertEquals(1850, change.getOldRawXp());
        assertEquals(650, change.getRawXp());
        assertEquals(17, change.getOldLevel());
        assertEquals(10, change.getLevel());
        assertEquals(12, change.getOldCapacity());
        assertEquals(10, change.getCapacity());
        assertEquals(10, change.getHealth(), 0.0f);
        assertEquals(10, change.getSatiation());
        assertEquals(9, change.getNutrition());
    }

    private void assertCapacityAfterDebit(int rawXp, int remaining, int level, int capacity) {
        DrawProjection<Integer> result = draw(offers, 1, rawXp, 0.5, singletonList(4), bound -> 0, 8, 8, 8).get();
        assertPayment(result, Outcome.ENCHANT_ITEM, 400, -400);
        ExperienceChange change = result.getChange()
            .get();
        assertEquals(rawXp, change.getOldRawXp());
        assertEquals(remaining, change.getRawXp());
        assertEquals(9, change.getOldLevel());
        assertEquals(level, change.getLevel());
        assertEquals(8, change.getOldCapacity());
        assertEquals(capacity, change.getCapacity());
        assertEquals(capacity, change.getHealth(), 0.0f);
        assertEquals(capacity, change.getSatiation());
        assertEquals(capacity, change.getNutrition());
    }

    private static void assertSkipped(EnchantmentCheckout checkout, int tier) {
        Optional<DrawProjection<Integer>> result = draw(
            checkout,
            tier,
            1200,
            Double.NaN,
            singletonList(1),
            NO_TICKETS,
            Float.NaN,
            8,
            8);
        assertFalse(result.isPresent());
    }

    private static Optional<DrawProjection<Integer>> draw(EnchantmentCheckout checkout, int tier, int rawXp,
        double roll, List<Integer> candidates, LongUnaryOperator tickets, float health, int satiation, int nutrition) {
        return EnchantmentProgression.drawRegular(
            checkout,
            tier,
            rawXp,
            roll,
            candidates,
            (picked, candidate) -> false,
            candidate -> true,
            candidate -> candidate,
            candidate -> 1,
            tickets,
            health,
            satiation,
            nutrition);
    }

    private static void assertSequence(DrawProjection<Integer> result, long remaining, Integer... selected) {
        EnchantmentSequence<Integer> sequence = result.getDraw()
            .getSequence();
        assertEquals(asList(selected), sequence.getSelected());
        assertEquals(
            remaining,
            sequence.getBudget()
                .getRemaining());
    }

    private static void assertPayment(DrawProjection<Integer> result, Outcome outcome, int cost, int delta) {
        Decision payment = result.getDraw()
            .getPayment();
        assertEquals(outcome, payment.getOutcome());
        assertEquals(cost, payment.getRawXpCost());
        assertEquals(delta, payment.getRequestedRawXpDelta());
    }
}
