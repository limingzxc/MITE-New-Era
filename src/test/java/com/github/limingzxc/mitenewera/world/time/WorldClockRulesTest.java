package com.github.limingzxc.mitenewera.world.time;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class WorldClockRulesTest {

    @Test
    public void wa01DisplayedDayChangesSixThousandTicksBeforeTheMoonBucket() {
        assertEquals(6000, WorldClockRules.adjustedTimeOfDay(0L));
        assertEquals(1, WorldClockRules.dayOfWorld(0L));
        assertEquals(23999, WorldClockRules.adjustedTimeOfDay(17999L));
        assertEquals(1, WorldClockRules.dayOfWorld(17999L));
        assertEquals(0, WorldClockRules.adjustedTimeOfDay(18000L));
        assertEquals(2, WorldClockRules.dayOfWorld(18000L));
        assertEquals(1L, WorldClockRules.moonEventDay(18000L));
        assertEquals(1L, WorldClockRules.moonEventDay(23999L));
        assertEquals(2L, WorldClockRules.moonEventDay(24000L));
    }

    @Test
    public void rawRemainderAndAdjustedClockWrapAtDifferentBoundaries() {
        assertEquals(23999, WorldClockRules.rawTimeOfDay(23999L));
        assertEquals(5999, WorldClockRules.adjustedTimeOfDay(23999L));
        assertEquals(0, WorldClockRules.rawTimeOfDay(24000L));
        assertEquals(6000, WorldClockRules.adjustedTimeOfDay(24000L));
    }

    @Test
    public void wa02DaytimeStrictlyExcludesBothEndpoints() {
        assertEquals(5000, WorldClockRules.adjustedTimeOfDay(23000L));
        assertFalse(WorldClockRules.isDaytime(23000L));
        assertTrue(WorldClockRules.isDaytime(23001L));
        assertTrue(WorldClockRules.isDaytime(12999L));
        assertEquals(19000, WorldClockRules.adjustedTimeOfDay(13000L));
        assertFalse(WorldClockRules.isDaytime(13000L));
        assertEquals(21000, WorldClockRules.SLEEP_TIME);
    }

    @Test
    public void moonPhasesUseEventBucketsAndTheEightDocumentedFactors() {
        float[] factors = { 1.0f, .75f, .5f, .25f, 0.0f, .25f, .5f, .75f };
        for (int phase = 0; phase < 8; phase++) {
            long age = (phase + 7L) * 24000L;
            assertEquals(phase, WorldClockRules.moonPhase(age));
            assertEquals(factors[phase], WorldClockRules.moonPhaseFactor(phase), 0.0f);
            assertEquals(phase, WorldClockRules.moonPhase(age + 23999L));
        }
    }

    @Test
    public void wa03SpecialMoonDatesUseUnadjustedBucketsAndBlueExcludesBlood() {
        assertTrue(WorldClockRules.isHarvestMoon(23L * 24000L, false));
        assertFalse(WorldClockRules.isBloodMoon(23L * 24000L, false));
        assertTrue(WorldClockRules.isBloodMoon(31L * 24000L, false));
        assertFalse(WorldClockRules.isBlueMoon(31L * 24000L, false));
        assertTrue(WorldClockRules.isMoonDog(119L * 24000L, false));
        assertTrue(WorldClockRules.isBlueMoon(127L * 24000L, false));
        assertFalse(WorldClockRules.isBloodMoon(127L * 24000L, false));
        assertFalse(WorldClockRules.isHarvestMoon(127L * 24000L, false));
    }

    @Test
    public void ordinaryFullMoonIsNotOneOfTheFourSpecialEvents() {
        long age = 7L * 24000L;
        assertEquals(0, WorldClockRules.moonPhase(age));
        assertFalse(WorldClockRules.isBloodMoon(age, false));
        assertFalse(WorldClockRules.isBlueMoon(age, false));
        assertFalse(WorldClockRules.isHarvestMoon(age, false));
        assertFalse(WorldClockRules.isMoonDog(age, false));
    }

    @Test
    public void specialEventDateRemainsTheSameWhenDisplayedDayRollsOver() {
        long bloodBucket = 31L * 24000L;
        assertTrue(WorldClockRules.isBloodMoon(bloodBucket + 17999L, false));
        assertTrue(WorldClockRules.isBloodMoon(bloodBucket + 18000L, false));
        assertEquals(33, WorldClockRules.dayOfWorld(bloodBucket + 18000L));
        assertEquals(32L, WorldClockRules.moonEventDay(bloodBucket + 18000L));
        assertTrue(WorldClockRules.isBloodMoon(bloodBucket + 23999L, false));
        assertFalse(WorldClockRules.isBloodMoon(bloodBucket + 24000L, false));
    }

    @Test
    public void nightOnlyQueriesRetainStrictDaytimeBoundaries() {
        long bloodBucket = 31L * 24000L;
        assertFalse(WorldClockRules.isBloodMoon(bloodBucket, true));
        assertFalse(WorldClockRules.isBloodMoon(bloodBucket + 12999L, true));
        assertTrue(WorldClockRules.isBloodMoon(bloodBucket + 13000L, true));
        assertTrue(WorldClockRules.isBloodMoon(bloodBucket + 23000L, true));
        assertFalse(WorldClockRules.isBloodMoon(bloodBucket + 23001L, true));
        assertFalse(WorldClockRules.isHarvestMoon(23L * 24000L, true));
        assertTrue(WorldClockRules.isHarvestMoon(23L * 24000L + 18000L, true));
        assertFalse(WorldClockRules.isMoonDog(119L * 24000L, true));
        assertTrue(WorldClockRules.isMoonDog(119L * 24000L + 18000L, true));
        assertFalse(WorldClockRules.isBlueMoon(127L * 24000L, true));
        assertTrue(WorldClockRules.isBlueMoon(127L * 24000L + 18000L, true));
    }

    @Test
    public void negativeAgesUseJavaTruncationAndSignedRemainders() {
        assertEquals(-1, WorldClockRules.rawTimeOfDay(-1L));
        assertEquals(5999, WorldClockRules.adjustedTimeOfDay(-1L));
        assertEquals(1, WorldClockRules.dayOfWorld(-1L));
        assertEquals(1L, WorldClockRules.moonEventDay(-1L));
        assertEquals(-1, WorldClockRules.adjustedTimeOfDay(-6001L));
        assertEquals(1, WorldClockRules.dayOfWorld(-24000L));
        assertEquals(0L, WorldClockRules.moonEventDay(-24000L));
        assertTrue(WorldClockRules.isBlueMoon(-24000L, false));
        assertEquals(0, WorldClockRules.dayOfWorld(-48000L));
        assertEquals(-1L, WorldClockRules.moonEventDay(-48000L));
        assertEquals(-1, WorldClockRules.moonPhase(-48000L));
    }

    @Test
    public void extremeLongAgesRetainAdditionWrapNarrowingAndRemainderOrder() {
        assertEquals(7807, WorldClockRules.rawTimeOfDay(Long.MAX_VALUE));
        assertEquals(13807, WorldClockRules.adjustedTimeOfDay(Long.MAX_VALUE));
        assertEquals(-2084490793, WorldClockRules.dayOfWorld(Long.MAX_VALUE));
        assertEquals(384307168202283L, WorldClockRules.moonEventDay(Long.MAX_VALUE));
        assertEquals(3, WorldClockRules.moonPhase(Long.MAX_VALUE));
        assertEquals(-7808, WorldClockRules.rawTimeOfDay(Long.MIN_VALUE));
        assertEquals(-1808, WorldClockRules.adjustedTimeOfDay(Long.MIN_VALUE));
        assertEquals(-2084490793, WorldClockRules.dayOfWorld(Long.MIN_VALUE));
        assertEquals(-384307168202281L, WorldClockRules.moonEventDay(Long.MIN_VALUE));
        assertEquals(-1, WorldClockRules.moonPhase(Long.MIN_VALUE));
        assertEquals(2084490795, WorldClockRules.dayOfWorld(Long.MAX_VALUE - 6000L));
        assertEquals(Integer.MIN_VALUE, WorldClockRules.dayOfWorld(51539607522000L));
        assertEquals(-7, WorldClockRules.moonPhase(51539607552000L));
    }

    @Test(expected = IllegalArgumentException.class)
    public void negativePhaseDoesNotSilentlySelectANormalizedFactor() {
        WorldClockRules.moonPhaseFactor(-1);
    }

    @Test(expected = IllegalArgumentException.class)
    public void phaseBeyondTheDocumentedTableIsRejected() {
        WorldClockRules.moonPhaseFactor(8);
    }

    @Test
    public void snapshotUsesAgeForRulesAndPreservesIndependentVanillaDaylightTime() {
        WorldClockSnapshot snapshot = new WorldClockSnapshot(18000L, 5000L, 0);
        assertEquals(18000L, snapshot.getRawAge());
        assertEquals(5000L, snapshot.getVanillaDaylightTime());
        assertEquals(18000, snapshot.getRawTimeOfDay());
        assertEquals(0, snapshot.getAdjustedTimeOfDay());
        assertEquals(2, snapshot.getDayOfWorld());
        assertEquals(1L, snapshot.getMoonEventDay());
        assertEquals(1, snapshot.getMoonPhase());
        assertEquals(.75f, snapshot.getMoonPhaseFactor(), 0.0f);
        assertFalse(snapshot.isDaytime());
    }

    @Test
    public void instanceBloodAndBlueMoonQueriesAreLimitedToOverworld() {
        long bloodNight = 31L * 24000L + 18000L;
        long blueNight = 127L * 24000L + 18000L;
        assertTrue(new WorldClockSnapshot(bloodNight, 0L, 0).isBloodMoon(true));
        assertTrue(new WorldClockSnapshot(blueNight, 0L, 0).isBlueMoon(true));
        for (int dimension : new int[] { -2, -1, 1, 7 }) {
            WorldClockSnapshot blood = new WorldClockSnapshot(bloodNight, 0L, dimension);
            WorldClockSnapshot blue = new WorldClockSnapshot(blueNight, 0L, dimension);
            assertEquals(dimension, blood.getDimensionId());
            assertFalse(blood.isBloodMoon(false));
            assertFalse(blood.isBloodMoon(true));
            assertFalse(blue.isBlueMoon(false));
            assertFalse(blue.isBlueMoon(true));
        }
    }

    @Test
    public void harvestAndMoonDogInstanceQueriesRetainTheirDateOnlyDelegation() {
        for (int dimension : new int[] { 0, -2, -1, 1, 7 }) {
            assertTrue(new WorldClockSnapshot(23L * 24000L + 18000L, 0L, dimension).isHarvestMoon(true));
            assertTrue(new WorldClockSnapshot(119L * 24000L + 18000L, 0L, dimension).isMoonDog(true));
        }
    }

    @Test(expected = IllegalArgumentException.class)
    public void missingHostWorldIsRejectedBeforeSampling() {
        WorldClock.read(null);
    }
}
