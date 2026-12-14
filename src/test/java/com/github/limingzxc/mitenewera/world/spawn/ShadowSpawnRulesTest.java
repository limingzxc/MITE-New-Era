package com.github.limingzxc.mitenewera.world.spawn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;

@RunWith(Parameterized.class)
public class ShadowSpawnRulesTest {

    @Parameterized.Parameters(name = "bloodMoonNight={0}, desertBiome={1}")
    public static Object[][] environments() {
        return new Object[][] { { false, false, false }, { false, true, false }, { true, false, false },
            { true, true, true } };
    }

    private final boolean bloodMoonNight;
    private final boolean desertBiome;
    private final boolean allowedAboveLimit;

    public ShadowSpawnRulesTest(boolean bloodMoonNight, boolean desertBiome, boolean allowedAboveLimit) {
        this.bloodMoonNight = bloodMoonNight;
        this.desertBiome = desertBiome;
        this.allowedAboveLimit = allowedAboveLimit;
    }

    @Test
    public void belowLimit() {
        assertTrue(ShadowSpawnRules.passesOverworldHeight(31, bloodMoonNight, desertBiome));
    }

    @Test
    public void atLimit() {
        assertTrue(ShadowSpawnRules.passesOverworldHeight(32, bloodMoonNight, desertBiome));
    }

    @Test
    public void justAboveLimit() {
        assertEquals(allowedAboveLimit, ShadowSpawnRules.passesOverworldHeight(33, bloodMoonNight, desertBiome));
    }

    @Test
    public void wellAboveLimit() {
        assertEquals(allowedAboveLimit, ShadowSpawnRules.passesOverworldHeight(64, bloodMoonNight, desertBiome));
    }
}
