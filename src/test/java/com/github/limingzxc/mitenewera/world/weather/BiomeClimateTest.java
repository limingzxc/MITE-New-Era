package com.github.limingzxc.mitenewera.world.weather;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.farm.FarmlandRules;

public final class BiomeClimateTest {

    @Test
    public void world005TemperateAndAridProfiles() {
        check(BiomeClimate.PLAINS, .8f, .4f, false, false, .65f);
        check(BiomeClimate.DESERT, 1.6f, 0, false, false, 1.45f);
        check(BiomeClimate.FOREST, .7f, .8f, false, false, .55f);
    }

    @Test
    public void world005OnlyTaigaFreezesAndUnderworldIsDistinct() {
        check(BiomeClimate.TAIGA, .05f, .8f, true, false, 0);
        check(BiomeClimate.UNDERWORLD, 1f, 0, false, false, .85f);
    }

    @Test
    public void world005WetProfilesHaveDifferentDryingRates() {
        check(BiomeClimate.SWAMP, .8f, .9f, false, true, .15f);
        check(BiomeClimate.JUNGLE, 1.2f, .9f, false, true, .55f);
    }

    private static void check(BiomeClimate climate, float temperature, float rainfall, boolean icy, boolean wet,
        float drying) {
        assertEquals(temperature, climate.temperature, 0f);
        assertEquals(rainfall, climate.rainfall, 0f);
        assertEquals(icy, climate.isFreezing());
        assertEquals(wet, climate.isHighHumidity());
        assertEquals(drying, FarmlandRules.dryingChance(climate.temperature, climate.rainfall), .000001f);
    }
}
