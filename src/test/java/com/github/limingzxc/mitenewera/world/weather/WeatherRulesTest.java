package com.github.limingzxc.mitenewera.world.weather;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.time.WorldClockSnapshot;
import com.github.limingzxc.mitenewera.world.weather.WeatherRules.BloodMoonStorm;

public class WeatherRulesTest {

    @Test
    public void world005ClimateThresholdsKeepTheirInclusiveAndExclusiveBoundaries() {
        assertFalse(WeatherRules.isHighHumidity(.85f));
        assertTrue(WeatherRules.isHighHumidity(.8501f));
        assertFalse(WeatherRules.isHighHumidity(.8f));
        assertFalse(WeatherRules.isFreezing(.1501f));
        assertTrue(WeatherRules.isFreezing(.15f));
        assertTrue(WeatherRules.isFreezing(.1499f));
    }

    @Test
    public void world004MoonlightUsesSpecialMoonValuesAndOrdinaryPhaseFormula() {
        assertEquals(.6f, brightnessForEventDay(32), 0.0f);
        assertEquals(1.0f, brightnessForEventDay(24), 0.0f);
        assertEquals(1.1f, brightnessForEventDay(128), 0.0f);
        assertEquals(1.25f, brightnessForEventDay(8), 0.0f);
    }

    @Test
    public void world004OrdinaryRainInterpolationOnlyAppliesAboveTheBaseFloor() {
        WorldClockSnapshot fullMoon = atEventDay(8, 0);
        assertEquals(1.25f, WeatherRules.moonlightBrightness(fullMoon, 0.0f), 0.0f);
        assertEquals(1.0f, WeatherRules.moonlightBrightness(fullMoon, .5f), 0.000001f);
        assertEquals(.75f, WeatherRules.moonlightBrightness(fullMoon, 1.0f), 0.0f);

        WorldClockSnapshot newMoon = atEventDay(12, 0);
        assertEquals(.75f, WeatherRules.moonlightBrightness(newMoon, 1.0f), 0.0f);
    }

    @Test
    public void world004BloodMoonBrightnessIsNotReducedByRain() {
        assertEquals(.6f, WeatherRules.moonlightBrightness(atEventDay(32, 0), 1.0f), 0.0f);
    }

    @Test
    public void bloodAndBlueMoonActivationIsOverworldScoped() {
        assertEquals(1.25f, WeatherRules.moonlightBrightness(atEventDay(32, 1), 0.0f), 0.0f);
        assertEquals(1.25f, WeatherRules.moonlightBrightness(atEventDay(128, -1), 0.0f), 0.0f);
    }

    @Test
    public void harvestMoonBrightnessUsesThePureDatePredicateOutsideTheOverworld() {
        assertEquals(1.0f, WeatherRules.moonlightBrightness(atEventDay(24, 1), 0.0f), 0.0f);
    }

    @Test
    public void world004BloodMoonStormStartsAtTheDayBoundaryAndLasts13000Ticks() {
        BloodMoonStorm storm = WeatherRules.forcedBloodMoonStormForDay(32)
            .get();
        long expectedStart = 31L * 24000L;
        assertEquals(expectedStart, storm.getStartTick());
        assertEquals(13000L, storm.getDurationTicks());
        assertEquals(expectedStart + 13000L, storm.getEndTickExclusive());
    }

    @Test
    public void world004OnlyBloodMoonDaysHaveForcedStormEvents() {
        assertFalse(
            WeatherRules.forcedBloodMoonStormForDay(24)
                .isPresent());
        assertFalse(
            WeatherRules.forcedBloodMoonStormForDay(33)
                .isPresent());
        assertFalse(
            WeatherRules.forcedBloodMoonStormForDay(128)
                .isPresent());
    }

    @Test
    public void world004DoesNotCreateEventsBeforeDayOne() {
        assertFalse(
            WeatherRules.forcedBloodMoonStormForDay(0)
                .isPresent());
        assertFalse(
            WeatherRules.forcedBloodMoonStormForDay(-1)
                .isPresent());
    }

    @Test(expected = IllegalArgumentException.class)
    public void missingClockSnapshotIsRejected() {
        WeatherRules.moonlightBrightness(null, 0.0f);
    }

    private static float brightnessForEventDay(long eventDay) {
        return WeatherRules.moonlightBrightness(atEventDay(eventDay, 0), 0.0f);
    }

    private static WorldClockSnapshot atEventDay(long eventDay, int dimensionId) {
        long rawAge = (eventDay - 1L) * 24000L;
        return new WorldClockSnapshot(rawAge, 0L, dimensionId);
    }
}
