package com.github.limingzxc.mitenewera.item.repair;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.github.limingzxc.mitenewera.item.repair.RepairQuoteRules.Context;
import com.github.limingzxc.mitenewera.item.repair.RepairQuoteRules.ItemFacts;
import com.github.limingzxc.mitenewera.item.repair.RepairQuoteRules.Quote;
import com.github.limingzxc.mitenewera.item.repair.RepairQuoteRules.Reason;

public class RepairQuoteRulesTest {

    @Test
    public void ordinaryMaterialBatchLeavesTheSmallerRemainderForTheNextQuote() {
        Quote quote = RepairQuoteRules.quoteMaterial(item(100, 35, 5, 1, 1), material(2), context(1f, false, true));
        assertTrue(quote.canStart());
        assertEquals(1, quote.getConsumedMaterial());
        assertEquals(20, quote.getRestoredDamage());
        assertEquals(15, quote.getResultDamage());
    }

    @Test
    public void repairBatchStopsBeforeAnInsufficientLastUnit() {
        Quote quote = RepairQuoteRules.quoteMaterial(item(1000, 600, 4, 1, 1), material(5), context(1f, false, true));
        assertEquals(2, quote.getConsumedMaterial());
        assertEquals(500, quote.getRestoredDamage());
        assertEquals(100, quote.getResultDamage());
    }

    @Test
    public void aSecondBatchCanRepairTheRemainderUsingOnePartialUnit() {
        Quote first = RepairQuoteRules.quoteMaterial(item(1000, 600, 4, 1, 1), material(5), context(1f, false, true));
        ItemFacts remaining = item(1000, first.getResultDamage(), 4, 1, 1);
        Quote second = RepairQuoteRules.quoteMaterial(remaining, material(3), context(1f, false, true));
        assertEquals(1, second.getConsumedMaterial());
        assertEquals(100, second.getRestoredDamage());
        assertEquals(0, second.getResultDamage());
    }

    @Test
    public void initialDamageBelowOneFullUnitUsesOnePartialUnitImmediately() {
        Quote quote = RepairQuoteRules.quoteMaterial(item(1000, 1, 4, 1, 1), material(64), context(1f, false, true));
        assertEquals(1, quote.getConsumedMaterial());
        assertEquals(1, quote.getRestoredDamage());
        assertEquals(0, quote.getResultDamage());
    }

    @Test
    public void integerDivisionAndExactMultipleArePreserved() {
        Quote quote = RepairQuoteRules.quoteMaterial(item(101, 100, 4, 1, 1), material(8), context(1f, false, true));
        assertEquals(4, quote.getConsumedMaterial());
        assertEquals(100, quote.getRestoredDamage());
        assertEquals(0, quote.getResultDamage());
    }

    @Test
    public void oneMaterialUnitRepairsAtMostMaxOverCost() {
        Quote quote = RepairQuoteRules.quoteMaterial(item(1000, 100, 20, 1, 1), material(7), context(1f, false, true));
        assertEquals(2, quote.getConsumedMaterial());
        assertEquals(100, quote.getRestoredDamage());
        assertEquals(0, quote.getResultDamage());
    }

    @Test
    public void chainmailUsesDoubleNumeratorRule() {
        Quote quote = RepairQuoteRules
            .quoteMaterial(item(100, 60, 4, 1, 1, true), material(1), context(1f, false, true));
        assertEquals(1, quote.getConsumedMaterial());
        assertEquals(50, quote.getRestoredDamage());
        assertEquals(10, quote.getResultDamage());
    }

    @Test
    public void chainmailDoublesTheNumeratorBeforeIntegerDivision() {
        Quote quote = RepairQuoteRules
            .quoteMaterial(item(101, 100, 3, 1, 1, true), material(1), context(1f, false, true));
        assertEquals(1, quote.getConsumedMaterial());
        assertEquals(67, quote.getRestoredDamage());
        assertEquals(33, quote.getResultDamage());
    }

    @Test
    public void chainmailClampsActualRepairBeforeNarrowingItsDoubledNumerator() {
        Quote quote = RepairQuoteRules.quoteMaterial(
            item(Integer.MAX_VALUE, Integer.MAX_VALUE - 1, 1, 1, 1, true),
            material(Integer.MAX_VALUE),
            context(1f, false, true));
        assertEquals(1, quote.getConsumedMaterial());
        assertEquals(Integer.MAX_VALUE - 1, quote.getRestoredDamage());
        assertEquals(0, quote.getResultDamage());
    }

    @Test
    public void materialStackShortfallCapsTheQuoteWithoutInventingInputs() {
        Quote quote = RepairQuoteRules.quoteMaterial(item(100, 90, 10, 1, 1), material(1), context(1f, false, true));
        assertEquals(1, quote.getConsumedMaterial());
        assertEquals(10, quote.getRestoredDamage());
        assertEquals(80, quote.getResultDamage());
    }

    @Test
    public void zeroDamageTargetHasNoRepairQuote() {
        assertEquals(
            Reason.TARGET_NOT_DAMAGED,
            RepairQuoteRules.quoteMaterial(item(100, 0, 10, 1, 1), material(1), context(1f, false, true))
                .getReason());
    }

    @Test
    public void nonDamageableTargetIsRejectedButOrdinaryNonDamageableMaterialIsValid() {
        ItemFacts target = new ItemFacts("ordinary", "0", "iron", 1f, 1, 0, 0, 0, 1, false, false, false, false);
        assertEquals(
            Reason.TARGET_NOT_DAMAGEABLE,
            RepairQuoteRules.quoteMaterial(target, material(1), context(1f, false, true))
                .getReason());
        assertTrue(
            RepairQuoteRules.quoteMaterial(item(100, 10, 10, 1f, 1), material(1), context(1f, false, true))
                .canStart());
    }

    @Test
    public void fullyWornDamageableTargetCanStillReceiveAMaterialRepairQuote() {
        Quote quote = RepairQuoteRules.quoteMaterial(item(100, 100, 5, 1f, 1), material(2), context(1f, false, true));
        assertTrue(quote.canStart());
        // DIFF-P-024 repeats the first 20-point repair while enough damage and material remain.
        assertEquals(2, quote.getConsumedMaterial());
        assertEquals(40, quote.getRestoredDamage());
        assertEquals(60, quote.getResultDamage());
    }

    @Test
    public void stackedTargetIsRejectedBeforeMaterialConsumption() {
        ItemFacts stackedTarget = new ItemFacts("tool", "0", "iron", 1f, 2, 100, 20, 10, 1, true, false, false, false);
        Quote quote = RepairQuoteRules.quoteMaterial(stackedTarget, material(3), context(1f, false, true));
        assertEquals(Reason.TARGET_STACKED, quote.getReason());
        assertEquals(0, quote.getConsumedMaterial());
    }

    @Test
    public void wrongMaterialIsRejectedBeforeAnyTerms() {
        Quote quote = RepairQuoteRules
            .quoteMaterial(item(100, 20, 10, 1, 1), material("copper", 1), context(1f, false, true, false));
        assertEquals(Reason.MATERIAL_MISMATCH, quote.getReason());
        assertFalse(quote.canStart());
        assertEquals(0, quote.getConsumedMaterial());
    }

    @Test
    public void explicitRepairItemCompatibilityControlsInsteadOfMaterialNameEquality() {
        ItemFacts target = item(100, 20, 10, 1, 1);
        assertEquals(
            Reason.MATERIAL_MISMATCH,
            RepairQuoteRules.quoteMaterial(target, material("iron", 2), context(1f, false, true, false))
                .getReason());
        // Per-item repair material overrides may legitimately accept a differently named material.
        assertTrue(
            RepairQuoteRules.quoteMaterial(target, material("override", 2), context(1f, false, true, true))
                .canStart());
    }

    @Test
    public void softAnvilCannotRepairHarderTarget() {
        Quote quote = RepairQuoteRules.quoteMaterial(item(100, 20, 10, 2, 1), material(2), context(1.5f, false, true));
        assertEquals(Reason.STATION_MATERIAL_LOW, quote.getReason());
    }

    @Test
    public void equalAnvilFactorAndMaximumQualityAreAllowed() {
        Quote quote = RepairQuoteRules.quoteMaterial(item(100, 20, 10, 4, 3), material(2), context(4f, false, false));
        assertTrue(quote.canStart());
        assertEquals(20, quote.getRestoredDamage());
    }

    @Test
    public void qualityLimitIsCheckedBeforeThePlanIsExposed() {
        Quote quote = RepairQuoteRules.quoteMaterial(item(100, 20, 10, 1, 4), material(2), context(1f, false, true));
        assertEquals(Reason.QUALITY_UNSUPPORTED, quote.getReason());
        assertEquals(0, quote.getRestoredDamage());
    }

    @Test
    public void enabledRepairSkillsRequireTheExplicitCapability() {
        Quote quote = RepairQuoteRules.quoteMaterial(item(100, 20, 10, 1, 1), material(2), context(1f, true, false));
        assertEquals(Reason.SKILL_MISSING, quote.getReason());
        assertTrue(
            RepairQuoteRules.quoteMaterial(item(100, 20, 10, 1, 1), material(2), context(1f, true, true))
                .canStart());
    }

    @Test
    public void quoteDoesNotMutateSnapshotsOrGrantPermissionToConsume() {
        ItemFacts target = item(100, 35, 5, 1, 1);
        ItemFacts material = material(2);
        Quote quote = RepairQuoteRules.quoteMaterial(target, material, context(1f, false, true));
        assertEquals(35, target.getDamage());
        assertEquals(2, material.getCount());
        assertEquals(target, quote.getTarget());
        assertEquals(material, quote.getMaterial());
    }

    @Test
    public void quoteRetainsTargetIdentityFactsWithoutMakingAnOutputOrClearingTags() {
        ItemFacts target = new ItemFacts("tool", "variant", "iron", 1f, 1, 100, 35, 5, 2, true, true, true, false);
        ItemFacts material = material(2);
        Quote quote = RepairQuoteRules.quoteMaterial(target, material, context(1f, false, true));
        assertSame(target, quote.getTarget());
        assertEquals("variant", target.getSubtype());
        assertEquals(2, target.getQuality());
        assertTrue(target.isArtifact());
        assertTrue(target.isEnchanted());
        assertEquals(35, target.getDamage());
        assertEquals(15, quote.getResultDamage());
        assertEquals(2, material.getCount());
    }

    @Test
    public void rejectedQuoteExposesNoInputSnapshotsOrRepairTerms() {
        Quote quote = RepairQuoteRules.quoteMaterial(item(100, 20, 10, 1, 4), material(2), context(1f, false, true));
        assertFalse(quote.canStart());
        assertNull(quote.getTarget());
        assertNull(quote.getMaterial());
        assertEquals(0, quote.getConsumedMaterial());
        assertEquals(0, quote.getRestoredDamage());
        assertEquals(0, quote.getResultDamage());
    }

    @Test
    public void missingInputsAreRejectedWithoutAPlan() {
        assertEquals(
            Reason.NO_TARGET,
            RepairQuoteRules.quoteMaterial(null, material(1), context(1f, false, true))
                .getReason());
        assertEquals(
            Reason.NO_MATERIAL,
            RepairQuoteRules.quoteMaterial(item(100, 1, 5, 1, 1), null, context(1f, false, true))
                .getReason());
    }

    @Test
    public void invalidFactsAndContextsFailClosed() {
        assertThrows(IllegalArgumentException.class, () -> item(100, -1, 5, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new Context(0f, 2, false, false, true));
        assertThrows(IllegalArgumentException.class, () -> new Context(1f, 8, false, false, true));
        assertThrows(
            IllegalArgumentException.class,
            () -> new ItemFacts("tool", "0", "iron", Float.NaN, 1, 100, 1, 1, 0, true, false, false, false));
        assertThrows(IllegalArgumentException.class, () -> item(100, 101, 5, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> item(100, 1, 0, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> material(0));
        assertThrows(IllegalArgumentException.class, () -> new Context(Float.POSITIVE_INFINITY, 2, false, false, true));
        assertThrows(
            IllegalArgumentException.class,
            () -> RepairQuoteRules.quoteMaterial(item(100, 1, 5, 1, 1), material(1), null));
    }

    @Test
    public void zeroIntegerRepairAmountFailsBeforeAFreeOrNonProgressingPlan() {
        assertThrows(
            ArithmeticException.class,
            () -> RepairQuoteRules.quoteMaterial(item(100, 50, 101, 1, 1), material(3), context(1f, false, true)));
    }

    @Test
    public void successfulQuoteExposesOnlyTheMaterialRepairBranchPlan() {
        Quote quote = RepairQuoteRules.quoteMaterial(item(900, 90, 30, 1, 1), material(3), context(1f, false, true));
        assertEquals(3, quote.getConsumedMaterial());
        assertEquals(90, quote.getRestoredDamage());
        assertEquals(0, quote.getResultDamage());
    }

    private static Context context(float anvilFactor, boolean skills, boolean hasSkill) {
        return context(anvilFactor, skills, hasSkill, true);
    }

    private static Context context(float anvilFactor, boolean skills, boolean hasSkill, boolean materialMatches) {
        return new Context(anvilFactor, 3, skills, hasSkill, materialMatches);
    }

    private static ItemFacts item(int max, int damage, int cost, float factor, int quality) {
        return item(max, damage, cost, factor, quality, false);
    }

    private static ItemFacts item(int max, int damage, int cost, float factor, int quality, boolean chainmail) {
        return new ItemFacts("tool", "0", "iron", factor, 1, max, damage, cost, quality, true, false, false, chainmail);
    }

    private static ItemFacts material(int count) {
        return material("iron", count);
    }

    private static ItemFacts material(String material, int count) {
        return new ItemFacts("material", "0", material, 1f, count, 0, 0, 0, 0, false, false, false, false);
    }
}
