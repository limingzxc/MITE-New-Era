package com.github.limingzxc.mitenewera.item.enchanting;

import static com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.ItemKind.REGULAR;
import static com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.ItemKind.UNENCHANTED_GOLDEN_APPLE;
import static com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.ItemKind.WATER_BOTTLE;
import static com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.TableType.OTHER;
import static java.util.Arrays.asList;
import static java.util.Collections.emptyList;
import static java.util.Collections.singletonList;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.IntUnaryOperator;
import java.util.function.LongUnaryOperator;

import org.junit.Test;

import com.github.limingzxc.mitenewera.item.enchant.EnchantPaymentRules.Decision;
import com.github.limingzxc.mitenewera.item.enchant.EnchantPaymentRules.Outcome;
import com.github.limingzxc.mitenewera.item.enchanting.EnchantmentCheckout.BookDecision;
import com.github.limingzxc.mitenewera.item.enchanting.EnchantmentProgression.BookProjection;
import com.github.limingzxc.mitenewera.player.progression.ProgressionRules.ExperienceChange;

/** G02-38 / ADV-002, ADV-003 and SURV-002..004. All entries have their levels set before the draw. */
public class BookEnchantmentProgressionTest {

    private static final Entry A = new Entry(2, 2, 2);
    private static final Entry B = new Entry(3, 4, 3);
    private static final Entry C = new Entry(5, 3, 1);
    private static final LongUnaryOperator NO_TICKET = bound -> {
        throw new AssertionError("Unexpected weighted draw");
    };
    private static final IntUnaryOperator NO_INDEX = bound -> {
        throw new AssertionError("Unexpected retention draw");
    };

    // P = E = 24, quotes 8, 16 and 24.
    private final EnchantmentCheckout offers = new EnchantmentCheckout(5, OTHER, REGULAR, 24, 0, 0);

    @Test
    public void invalidTiersHaveNoBookDecision() {
        assertSkipped(offers, 0);
        assertSkipped(offers, 4);
    }

    @Test
    public void zeroQuotesHaveNoBookDecision() {
        EnchantmentCheckout zero = new EnchantmentCheckout(5, OTHER, REGULAR, 0, 0, 0);
        for (int tier = 1; tier <= 3; tier++) {
            assertSkipped(zero, tier);
        }
    }

    @Test
    public void specialItemsCannotUseTheBookProjection() {
        EnchantmentCheckout bottle = new EnchantmentCheckout(5, OTHER, WATER_BOTTLE, 24, 0, 0);
        EnchantmentCheckout apple = new EnchantmentCheckout(5, OTHER, UNENCHANTED_GOLDEN_APPLE, 24, 0, 0);
        for (int tier = 1; tier <= 3; tier++) {
            assertSkipped(bottle, tier);
            assertSkipped(apple, tier);
        }
    }

    @Test
    public void emptyPoolKeepsTheRefusalWithoutGrowth() {
        BookProjection<Entry> result = draw(offers, 2, 1600, 0.5, emptyList(), NO_TICKET, NO_INDEX, Float.NaN, 8, 8)
            .get();
        assertRefused(result, Outcome.NO_ENCHANTMENTS);
    }

    @Test
    public void oneXpShortGivesNeitherConversionNorGrowth() {
        // No assumptions about ticket consumption when the balance is insufficient.
        BookProjection<Entry> result = draw(offers, 2, 1599, 0.5, asList(A, B), b -> 0, b -> 0, Float.NaN, 8, 8)
            .get();
        assertRefused(result, Outcome.INSUFFICIENT_RAW_XP);
    }

    @Test
    public void exactBalancePaysTheQuoteAndPreservesLowValues() {
        // The budget is 18, but payment is based on the displayed quote of 16.
        Entry only = new Entry(4, 18, 1);
        BookProjection<Entry> result = draw(offers, 2, 1600, 0.75, singletonList(only), b -> 0, NO_INDEX, 3.5f, 5, 2)
            .get();
        ExperienceChange change = assertPaid(result, only, 1600);
        assertEquals(1600, change.getOldRawXp());
        assertEquals(0, change.getRawXp());
        assertEquals(16, change.getOldLevel());
        assertEquals(0, change.getLevel());
        assertEquals(12, change.getOldCapacity());
        assertEquals(6, change.getCapacity());
        assertValues(change, 3.5f, 5, 2);
    }

    @Test
    public void oneXpAcrossLevelTenChangesAllThreeLimits() {
        assertCapacityAfterDebit(1449, 649, 9, 8);
        assertCapacityAfterDebit(1450, 650, 10, 10);
    }

    @Test
    public void repeatedReadsKeepOneEntryOnePaymentAndOneProjection() {
        List<Long> weights = new ArrayList<>();
        List<Integer> sizes = new ArrayList<>();
        LongUnaryOperator tickets = bound -> {
            weights.add(bound);
            return weights.size() == 3 ? 1 : 2;
        };
        IntUnaryOperator index = bound -> {
            sizes.add(bound);
            return 1;
        };
        BookProjection<Entry> result = draw(offers, 3, 2600, 0.5, asList(A, B, C), tickets, index, 12.5f, 6, 11)
            .get();
        BookDecision<Entry> draw = result.getDraw();
        Decision payment = draw.getPayment();
        BookEnchantmentSelection<Entry> conversion = draw.getConversionRequest()
            .get();
        // Draw order B, C, A. Index 1 of the drawn list is C, not B from the input list.
        ExperienceChange change = assertPaid(result, C, 2400);
        assertSame(draw, result.getDraw());
        assertSame(payment, draw.getPayment());
        assertSame(
            conversion,
            draw.getConversionRequest()
                .get());
        assertSame(
            change,
            result.getChange()
                .get());
        assertEquals(asList(6L, 3L, 2L), weights);
        assertEquals(singletonList(3), sizes);
        assertEquals(2600, change.getOldRawXp());
        assertEquals(200, change.getRawXp());
        assertEquals(21, change.getOldLevel());
        assertEquals(5, change.getLevel());
        assertEquals(14, change.getOldCapacity());
        assertEquals(8, change.getCapacity());
        assertValues(change, 8, 6, 8);
    }

    private void assertCapacityAfterDebit(int rawXp, int remaining, int level, int capacity) {
        BookProjection<Entry> result = draw(offers, 1, rawXp, 0.5, singletonList(A), b -> 0, NO_INDEX, 12, 11, 10)
            .get();
        ExperienceChange change = assertPaid(result, A, 800);
        assertEquals(rawXp, change.getOldRawXp());
        assertEquals(remaining, change.getRawXp());
        assertEquals(15, change.getOldLevel());
        assertEquals(level, change.getLevel());
        assertEquals(12, change.getOldCapacity());
        assertEquals(capacity, change.getCapacity());
        assertValues(change, capacity, capacity, capacity);
    }

    private static void assertSkipped(EnchantmentCheckout checkout, int tier) {
        Optional<BookProjection<Entry>> result = draw(
            checkout,
            tier,
            2400,
            Double.NaN,
            singletonList(A),
            NO_TICKET,
            NO_INDEX,
            Float.NaN,
            8,
            8);
        assertFalse(result.isPresent());
    }

    private static void assertRefused(BookProjection<Entry> result, Outcome reason) {
        BookDecision<Entry> draw = result.getDraw();
        Decision payment = draw.getPayment();
        assertEquals(reason, payment.getOutcome());
        assertEquals(1600, payment.getRawXpCost());
        assertEquals(0, payment.getRequestedRawXpDelta());
        assertFalse(
            draw.getConversionRequest()
                .isPresent());
        assertFalse(
            result.getChange()
                .isPresent());
    }

    private static ExperienceChange assertPaid(BookProjection<Entry> result, Entry expected, int cost) {
        BookDecision<Entry> draw = result.getDraw();
        Decision payment = draw.getPayment();
        assertEquals(Outcome.ENCHANT_ITEM, payment.getOutcome());
        assertEquals(cost, payment.getRawXpCost());
        assertEquals(-cost, payment.getRequestedRawXpDelta());
        Entry retained = draw.getConversionRequest()
            .get()
            .getRetained()
            .get();
        assertSame(expected, retained);
        assertEquals(expected.level, retained.level);
        return result.getChange()
            .get();
    }

    private static void assertValues(ExperienceChange change, float health, int satiation, int nutrition) {
        assertEquals(health, change.getHealth(), 0.0f);
        assertEquals(satiation, change.getSatiation());
        assertEquals(nutrition, change.getNutrition());
    }

    private static Optional<BookProjection<Entry>> draw(EnchantmentCheckout checkout, int tier, int rawXp,
        double roll, List<Entry> candidates, LongUnaryOperator tickets, IntUnaryOperator index, float health,
        int satiation, int nutrition) {
        return EnchantmentProgression.drawBook(
            checkout,
            tier,
            rawXp,
            roll,
            candidates,
            (picked, candidate) -> false,
            entry -> true,
            entry -> entry.difficulty,
            entry -> entry.weight,
            tickets,
            index,
            health,
            satiation,
            nutrition);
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
}
