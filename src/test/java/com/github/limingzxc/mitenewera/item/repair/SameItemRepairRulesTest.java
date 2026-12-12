package com.github.limingzxc.mitenewera.item.repair;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.github.limingzxc.mitenewera.item.repair.SameItemRepairRules.Context;
import com.github.limingzxc.mitenewera.item.repair.SameItemRepairRules.ItemFacts;
import com.github.limingzxc.mitenewera.item.repair.SameItemRepairRules.Quote;
import com.github.limingzxc.mitenewera.item.repair.SameItemRepairRules.Reason;
import com.github.limingzxc.mitenewera.item.repair.SameItemRepairRules.Terms;

public class SameItemRepairRulesTest {

    private static final Context ALLOWED = new Context(100f, 7, false, false, true);

    @Test
    public void p19AddsOnlyRemainingDurabilityWithoutVanillaFivePercent() {
        Terms terms = ready(item(1000, 800), item(1000, 700), ALLOWED);
        assertEquals(
            500,
            terms.getOutput()
                .getDamage());
        assertEquals(
            1000,
            terms.getOutput()
                .getMaxDamage());
        assertEquals(50f, terms.getUnmodifiedDifficulty(), 0f);
        assertTrue(terms.isManufacturingXpExempt());
        assertEquals(
            1,
            terms.getOutput()
                .getCount());
        assertEquals(1, terms.getConsumedFirstCount());
        assertEquals(1, terms.getConsumedSecondCount());
    }

    @Test
    public void exactCapacityAndExcessBothProduceZeroDamageWithoutAdditionalOutput() {
        assertEquals(
            0,
            ready(item(1000, 300), item(1000, 700), ALLOWED).getOutput()
                .getDamage());
        Terms excess = ready(item(1000, 1), item(1000, 1), ALLOWED);
        assertEquals(
            0,
            excess.getOutput()
                .getDamage());
        assertEquals(
            1,
            excess.getOutput()
                .getCount());
        assertEquals(1, excess.getConsumedFirstCount());
        assertEquals(1, excess.getConsumedSecondCount());
    }

    @Test
    public void integerMaximumDoesNotOverflowBeforeClampingTheRemainingSum() {
        ItemFacts nearlyNew = item(Integer.MAX_VALUE, 1);
        assertEquals(
            0,
            ready(nearlyNew, nearlyNew, ALLOWED).getOutput()
                .getDamage());
        assertEquals(
            Integer.MAX_VALUE - 3,
            ready(
                item(Integer.MAX_VALUE, Integer.MAX_VALUE - 1),
                item(Integer.MAX_VALUE, Integer.MAX_VALUE - 2),
                ALLOWED).getOutput()
                    .getDamage());
    }

    @Test
    public void fullyWornFactsFollowTheSameFormulaWithoutInventedFreeDurability() {
        assertEquals(
            600,
            ready(item(1000, 1000), item(1000, 600), ALLOWED).getOutput()
                .getDamage());
        assertEquals(
            1000,
            ready(item(1000, 1000), item(1000, 1000), ALLOWED).getOutput()
                .getDamage());
        assertEquals(
            1,
            ready(item(1, 1), item(1, 1), ALLOWED).getOutput()
                .getDamage());
    }

    @Test
    public void modeledQualityArtifactSubtypeAndDyeAreRetainedWithoutChangingInputs() {
        ItemFacts first = facts("item:coat", 7, 1, 6, true, true, 1000, 800, false, 0x123456);
        ItemFacts second = facts("item:coat", 7, 1, 6, true, true, 1000, 700, false, 0x123456);
        ItemFacts output = ready(first, second, ALLOWED).getOutput();
        assertNotSame(first, output);
        assertNotSame(second, output);
        assertEquals("item:coat", output.getItemId());
        assertEquals(7, output.getSubtype());
        assertEquals(6, output.getQuality());
        assertTrue(output.isArtifact());
        assertTrue(output.isRepairable());
        assertFalse(output.isEnchanted());
        assertEquals(Integer.valueOf(0x123456), output.getDyeColor());
        assertEquals(800, first.getDamage());
        assertEquals(700, second.getDamage());
        assertEquals(6, first.getQuality());
        assertEquals(Integer.valueOf(0x123456), second.getDyeColor());
    }

    @Test
    public void lowestProductionDifficultyIsHalvedAsFloatAndManufacturingXpIsAlwaysExempt() {
        for (float[] vector : new float[][] { { 0f, 0f }, { 1f, .5f }, { 99f, 49.5f },
            { Float.MAX_VALUE, Float.MAX_VALUE / 2f } }) {
            Terms terms = ready(item(1000, 800), item(1000, 700), new Context(vector[0], 7, false, false, true));
            assertEquals(vector[1], terms.getUnmodifiedDifficulty(), 0f);
            assertTrue(terms.isManufacturingXpExempt());
        }
    }

    @Test
    public void missingInputsRejectWithoutOutputOrConsumptionTerms() {
        rejected(Reason.NO_FIRST_INPUT, null, item(1000, 700), ALLOWED);
        rejected(Reason.NO_SECOND_INPUT, item(1000, 800), null, ALLOWED);
        rejected(Reason.NO_FIRST_INPUT, null, null, ALLOWED);
        assertThrows(IllegalArgumentException.class, () -> SameItemRepairRules.quote(null, null, null));
    }

    @Test
    public void bothInputsMustBeSingletons() {
        ItemFacts stack = facts("item:tool", 0, 2, 2, false, true, 1000, 700, false, null);
        rejected(Reason.STACKED_INPUT, stack, item(1000, 800), ALLOWED);
        rejected(Reason.STACKED_INPUT, item(1000, 800), stack, ALLOWED);
    }

    @Test
    public void bothInputsMustBeRepairableEvenIfTheirOtherFactsMatch() {
        ItemFacts nonRepairable = facts("item:tool", 0, 1, 2, false, false, 1000, 700, false, null);
        rejected(Reason.NON_REPAIRABLE_INPUT, nonRepairable, item(1000, 800), ALLOWED);
        rejected(Reason.NON_REPAIRABLE_INPUT, item(1000, 800), nonRepairable, ALLOWED);
    }

    @Test
    public void differentItemSubtypeArtifactOrUnresolvedAdditionalIdentityCannotMerge() {
        for (ItemFacts mismatch : new ItemFacts[] { facts("item:other", 0, 1, 2, false, true, 1000, 700, false, null),
            facts("item:tool", 1, 1, 2, false, true, 1000, 700, false, null),
            facts("item:tool", 0, 1, 2, true, true, 1000, 700, false, null) }) {
            rejected(Reason.IDENTITY_MISMATCH, item(1000, 800), mismatch, ALLOWED);
        }
        rejected(Reason.IDENTITY_MISMATCH, item(1000, 800), item(1000, 700), new Context(100f, 7, false, false, false));
    }

    @Test
    public void qualityAndMaximumDurabilityMustMatch() {
        ItemFacts differentQuality = facts("item:tool", 0, 1, 3, false, true, 1000, 700, false, null);
        rejected(Reason.QUALITY_MISMATCH, item(1000, 800), differentQuality, ALLOWED);
        rejected(Reason.DURABILITY_MISMATCH, item(1000, 800), item(999, 700), ALLOWED);
    }

    @Test
    public void bothInputsMustAlreadyBeDamaged() {
        rejected(Reason.UNDAMAGED_INPUT, item(1000, 0), item(1000, 700), ALLOWED);
        rejected(Reason.UNDAMAGED_INPUT, item(1000, 800), item(1000, 0), ALLOWED);
    }

    @Test
    public void enchantmentOnEitherInputIsRejectedForTheWorkGridBranch() {
        ItemFacts enchanted = facts("item:tool", 0, 1, 2, false, true, 1000, 700, true, null);
        rejected(Reason.ENCHANTED_INPUT, enchanted, item(1000, 800), ALLOWED);
        rejected(Reason.ENCHANTED_INPUT, item(1000, 800), enchanted, ALLOWED);
    }

    @Test
    public void differentColorsAndDifferentDyeSemanticsAreRejected() {
        ItemFacts black = facts("item:tool", 0, 1, 2, false, true, 1000, 800, false, 0);
        ItemFacts white = facts("item:tool", 0, 1, 2, false, true, 1000, 700, false, 0xFFFFFF);
        rejected(Reason.DYE_MISMATCH, black, white, ALLOWED);
        rejected(Reason.DYE_MISMATCH, black, item(1000, 700), ALLOWED);
        assertEquals(
            Integer.valueOf(0),
            ready(black, black, ALLOWED).getOutput()
                .getDyeColor());
    }

    @Test
    public void qualityCapabilityBoundaryAndOptionalSkillGateRemainDistinct() {
        ItemFacts first = item(1000, 800);
        ItemFacts second = item(1000, 700);
        rejected(Reason.QUALITY_UNSUPPORTED, first, second, new Context(100f, 1, false, true, true));
        assertEquals(
            500,
            ready(first, second, new Context(100f, 2, false, false, true)).getOutput()
                .getDamage());
        rejected(Reason.SKILL_MISSING, first, second, new Context(100f, 2, true, false, true));
        assertEquals(
            500,
            ready(first, second, new Context(100f, 2, true, true, true)).getOutput()
                .getDamage());
    }

    @Test
    public void rejectedQuotationDoesNotPoisonFactsForALaterValidRequest() {
        ItemFacts first = item(1000, 800);
        ItemFacts second = item(1000, 700);
        rejected(Reason.IDENTITY_MISMATCH, first, second, new Context(100f, 7, false, false, false));
        Terms terms = ready(first, second, ALLOWED);
        assertEquals(
            500,
            terms.getOutput()
                .getDamage());
        assertEquals(800, first.getDamage());
        assertEquals(700, second.getDamage());
    }

    @Test
    public void invalidContextValuesAreRejectedBeforeAnyQuotation() {
        for (float difficulty : new float[] { -1f, Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY }) {
            assertThrows(IllegalArgumentException.class, () -> new Context(difficulty, 7, false, false, true));
        }
        for (int quality : new int[] { -1, 8 }) {
            assertThrows(IllegalArgumentException.class, () -> new Context(100f, quality, false, false, true));
        }
    }

    @Test
    public void invalidItemFactsAreRejectedWithoutNormalizingThem() {
        for (String id : new String[] { null, "", "  " }) {
            assertThrows(IllegalArgumentException.class, () -> facts(id, 0, 1, 2, false, true, 1000, 700, false, null));
        }
        for (int subtype : new int[] { -1, 32768 }) {
            assertThrows(
                IllegalArgumentException.class,
                () -> facts("item:tool", subtype, 1, 2, false, true, 1000, 700, false, null));
        }
        for (int quality : new int[] { -1, 8 }) {
            assertThrows(
                IllegalArgumentException.class,
                () -> facts("item:tool", 0, 1, quality, false, true, 1000, 700, false, null));
        }
        assertThrows(
            IllegalArgumentException.class,
            () -> facts("item:tool", 0, 0, 2, false, true, 1000, 700, false, null));
        assertThrows(IllegalArgumentException.class, () -> item(-1, 0));
        assertThrows(IllegalArgumentException.class, () -> item(0, 0));
        assertThrows(IllegalArgumentException.class, () -> item(1000, -1));
        assertThrows(IllegalArgumentException.class, () -> item(1000, 1001));
        for (int color : new int[] { -1, 0x1000000 }) {
            assertThrows(
                IllegalArgumentException.class,
                () -> facts("item:tool", 0, 1, 2, false, true, 1000, 700, false, color));
        }
    }

    private static ItemFacts item(int maxDamage, int damage) {
        return facts("item:tool", 0, 1, 2, false, true, maxDamage, damage, false, null);
    }

    private static ItemFacts facts(String itemId, int subtype, int count, int quality, boolean artifact,
        boolean repairable, int maxDamage, int damage, boolean enchanted, Integer dyeColor) {
        return new ItemFacts(
            itemId,
            subtype,
            count,
            quality,
            artifact,
            repairable,
            maxDamage,
            damage,
            enchanted,
            dyeColor);
    }

    private static Terms ready(ItemFacts first, ItemFacts second, Context context) {
        Quote quote = SameItemRepairRules.quote(first, second, context);
        assertTrue(quote.canStart());
        assertEquals(Reason.READY, quote.getReason());
        return quote.getTerms();
    }

    private static void rejected(Reason reason, ItemFacts first, ItemFacts second, Context context) {
        Quote quote = SameItemRepairRules.quote(first, second, context);
        assertFalse(quote.canStart());
        assertEquals(reason, quote.getReason());
        assertNull(quote.getTerms());
    }
}
