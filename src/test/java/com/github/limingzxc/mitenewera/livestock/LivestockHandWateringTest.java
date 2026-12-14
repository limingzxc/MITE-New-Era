package com.github.limingzxc.mitenewera.livestock;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.JUnitCore;

public class LivestockHandWateringTest {

    public static void main(String[] args) {
        JUnitCore.main(LivestockHandWateringTest.class.getName());
    }

    @Test
    public void justBelowHalfAcceptsOneWaterContainer() {
        LivestockWellness before = new LivestockWellness(0f, Math.nextDown(.5f), 1f);
        assertWatered(before, 1f, .75f);
    }

    @Test
    public void atOrAboveHalfLeavesWaterContainerUntouched() {
        for (float water : new float[] { .5f, Math.nextUp(.5f), 1f }) {
            assertRejected(new LivestockWellness(.125f, water, .25f), true, 1f);
        }
    }

    @Test
    public void nonWaterContainerNeverExchanges() {
        assertRejected(new LivestockWellness(1f, 0f, 1f), false, 1f);
        assertRejected(new LivestockWellness(1f, .5f, 1f), false, 1f);
    }

    @Test
    public void scalesOnlyWaterWithExternalVolume() {
        LivestockWellness before = new LivestockWellness(.875f, .125f, .375f);
        assertWatered(before, .5f, .25f);
        assertWatered(before, 1f, .375f);
        assertWatered(before, 2f, .625f);
        assertEquals(.125f, before.getWater(), 0f);
    }

    @Test
    public void reachesOrCapsAtOneFromZero() {
        LivestockWellness before = new LivestockWellness(.25f, 0f, 0f);
        assertWatered(before, 4f, 1f);
        assertWatered(before, 8f, 1f);
    }

    @Test
    public void reachingHalfStopsTheNextExchange() {
        LivestockWellness before = new LivestockWellness(1f, .25f, 1f);
        LivestockWellness after = assertWatered(before, 1f, .5f);
        assertRejected(after, true, 1f);
    }

    @Test
    public void checksVolumeOnlyForEligibleAttempts() {
        LivestockWellness thirsty = new LivestockWellness(1f, 0f, 1f);
        LivestockWellness full = new LivestockWellness(1f, 1f, 1f);
        for (float volume : new float[] { 0f, -1f, Float.NaN, Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY }) {
            assertThrows(IllegalArgumentException.class, () -> LivestockHandWatering.evaluate(thirsty, true, volume));
            assertRejected(thirsty, false, volume);
            assertRejected(full, true, volume);
        }
    }

    @Test
    public void requiresSnapshot() {
        assertThrows(NullPointerException.class, () -> LivestockHandWatering.evaluate(null, false, 1f));
    }

    private static LivestockWellness assertWatered(LivestockWellness before, float volume, float expectedWater) {
        LivestockHandWatering result = LivestockHandWatering.evaluate(before, true, volume);
        LivestockWellness after = result.getWellness();
        assertTrue(result.requestsEmptyContainer());
        assertEquals(expectedWater, after.getWater(), 0f);
        assertEquals(before.getFood(), after.getFood(), 0f);
        assertEquals(before.getFreedom(), after.getFreedom(), 0f);
        return after;
    }

    private static void assertRejected(LivestockWellness before, boolean waterContainer, float volume) {
        LivestockHandWatering result = LivestockHandWatering.evaluate(before, waterContainer, volume);
        assertFalse(result.requestsEmptyContainer());
        assertSame(before, result.getWellness());
    }
}
