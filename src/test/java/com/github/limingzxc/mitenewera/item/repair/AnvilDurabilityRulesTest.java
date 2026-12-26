package com.github.limingzxc.mitenewera.item.repair;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class AnvilDurabilityRulesTest {

    @Test
    public void copperAndIronMaterialFactorsProduceTheirDocumentedCapacity() {
        assertEquals(198400, inspect(0, 4).getCapacity());
        assertEquals(396800, inspect(0, 8).getCapacity());
        assertEquals(12697600, inspect(0, 256).getCapacity());
    }

    @Test
    public void exactHalfAndEightyPercentBoundariesAdvanceAnvilStage() {
        assertEquals(0, inspect(99199, 4).getStage());
        assertEquals(1, inspect(99200, 4).getStage());
        assertEquals(1, inspect(99201, 4).getStage());
        assertEquals(1, inspect(158719, 4).getStage());
        assertEquals(2, inspect(158720, 4).getStage());
        assertEquals(2, inspect(158721, 4).getStage());
    }

    @Test
    public void zeroWearRemainsStageZeroAndOnlyFullWearDestroysAnvil() {
        assertEquals(0, inspect(0, 4).getStage());
        assertFalse(inspect(0, 4).isDestroyed());
        assertEquals(2, inspect(198399, 4).getStage());
        assertFalse(inspect(198399, 4).isDestroyed());
        assertEquals(3, inspect(198400, 4).getStage());
        assertTrue(inspect(198400, 4).isDestroyed());
    }

    @Test
    public void thresholdsScaleWithCapacityInsteadOfUsingFixedDamageValues() {
        assertEquals(0, inspect(198399, 8).getStage());
        assertEquals(1, inspect(198400, 8).getStage());
        assertEquals(1, inspect(317439, 8).getStage());
        assertEquals(2, inspect(317440, 8).getStage());
        assertEquals(2, inspect(396799, 8).getStage());
        assertEquals(3, inspect(396800, 8).getStage());
    }

    @Test
    public void largestIntCapacityUsesSafeIntegerThresholdComparisons() {
        AnvilDurabilityRules.Inspection largest = inspect(0, 43296);
        assertEquals(2147481600, largest.getCapacity());
        assertEquals(0, inspect(1073740799, 43296).getStage());
        assertEquals(1, inspect(1073740800, 43296).getStage());
        assertEquals(2, inspect(1717985280, 43296).getStage());
        assertEquals(2, inspect(2147481599, 43296).getStage());
        assertEquals(3, inspect(2147481600, 43296).getStage());

        assertEquals(
            AnvilDurabilityRules.Status.CAPACITY_OVERFLOW,
            AnvilDurabilityRules.inspect(0, 43297)
                .getStatus());
    }

    @Test
    public void rejectedDamageDoesNotReportAValidStageOrDestruction() {
        AnvilDurabilityRules.Inspection negative = AnvilDurabilityRules.inspect(-1, 4);
        assertEquals(AnvilDurabilityRules.Status.INVALID_DAMAGE, negative.getStatus());
        assertEquals(-1, negative.getDamage());
        assertEquals(198400, negative.getCapacity());
        assertEquals(0, negative.getStage());
        assertFalse(negative.isDestroyed());

        AnvilDurabilityRules.Inspection excessive = AnvilDurabilityRules.inspect(198401, 4);
        assertEquals(AnvilDurabilityRules.Status.INVALID_DAMAGE, excessive.getStatus());
        assertEquals(0, excessive.getStage());
        assertFalse(excessive.isDestroyed());
    }

    @Test
    public void stageIsMonotoneAcrossThresholds() {
        int[] damages = { 0, 99199, 99200, 99201, 158719, 158720, 158721, 198399, 198400 };
        int previous = -1;
        for (int damage : damages) {
            int stage = inspect(damage, 4).getStage();
            assertTrue("Stage decreased at damage " + damage, stage >= previous);
            previous = stage;
        }
    }

    @Test
    public void invalidFactorDamageAndCapacityOverflowAreRejected() {
        assertEquals(
            AnvilDurabilityRules.Status.INVALID_FACTOR,
            AnvilDurabilityRules.inspect(0, 0)
                .getStatus());
        assertEquals(
            AnvilDurabilityRules.Status.INVALID_FACTOR,
            AnvilDurabilityRules.inspect(0, -1)
                .getStatus());
        assertEquals(
            AnvilDurabilityRules.Status.CAPACITY_OVERFLOW,
            AnvilDurabilityRules.inspect(0, 50000)
                .getStatus());
        assertEquals(
            AnvilDurabilityRules.Status.INVALID_DAMAGE,
            AnvilDurabilityRules.inspect(-1, 4)
                .getStatus());
        assertEquals(
            AnvilDurabilityRules.Status.INVALID_DAMAGE,
            AnvilDurabilityRules.inspect(198401, 4)
                .getStatus());
    }

    private static AnvilDurabilityRules.Inspection inspect(int damage, int factor) {
        AnvilDurabilityRules.Inspection result = AnvilDurabilityRules.inspect(damage, factor);
        assertEquals(AnvilDurabilityRules.Status.READY, result.getStatus());
        return result;
    }
}
