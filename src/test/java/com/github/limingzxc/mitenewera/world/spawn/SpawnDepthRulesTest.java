package com.github.limingzxc.mitenewera.world.spawn;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.spawn.SpawnDepthRules.Candidate;
import com.github.limingzxc.mitenewera.world.weather.BiomeClimate;

public class SpawnDepthRulesTest {

    @Test
    public void ghoulIncludesHeight56AndNeedsOnlyBloodMoonNightAboveIt() {
        assertTrue(SpawnDepthRules.allowsOverworld(Candidate.GHOUL, 55, false, BiomeClimate.PLAINS));
        assertTrue(SpawnDepthRules.allowsOverworld(Candidate.GHOUL, 56, false, BiomeClimate.PLAINS));
        assertFalse(SpawnDepthRules.allowsOverworld(Candidate.GHOUL, 57, false, BiomeClimate.TAIGA));
        assertTrue(SpawnDepthRules.allowsOverworld(Candidate.GHOUL, 57, true, BiomeClimate.PLAINS));
    }

    @Test
    public void wightIncludesHeight48InWarmBiomesWithoutABloodMoon() {
        assertTrue(SpawnDepthRules.allowsOverworld(Candidate.WIGHT, 47, false, BiomeClimate.DESERT));
        assertTrue(SpawnDepthRules.allowsOverworld(Candidate.WIGHT, 48, false, BiomeClimate.DESERT));
        assertFalse(SpawnDepthRules.allowsOverworld(Candidate.WIGHT, 49, false, BiomeClimate.DESERT));
    }

    @Test
    public void wightAbove48NeedsBothFreezingClimateAndBloodMoonNight() {
        assertFalse(SpawnDepthRules.allowsOverworld(Candidate.WIGHT, 49, true, BiomeClimate.PLAINS));
        assertFalse(SpawnDepthRules.allowsOverworld(Candidate.WIGHT, 49, false, BiomeClimate.TAIGA));
        assertTrue(SpawnDepthRules.allowsOverworld(Candidate.WIGHT, 49, true, BiomeClimate.TAIGA));
    }

    @Test
    public void rejectsMissingInputsAndUnderworldClimateEvenAtLowHeight() {
        assertThrows(
            IllegalArgumentException.class,
            () -> SpawnDepthRules.allowsOverworld(null, 32, false, BiomeClimate.PLAINS));
        assertThrows(
            IllegalArgumentException.class,
            () -> SpawnDepthRules.allowsOverworld(Candidate.WIGHT, 32, false, null));
        assertThrows(
            IllegalArgumentException.class,
            () -> SpawnDepthRules.allowsOverworld(Candidate.GHOUL, 32, true, BiomeClimate.UNDERWORLD));
    }
}
