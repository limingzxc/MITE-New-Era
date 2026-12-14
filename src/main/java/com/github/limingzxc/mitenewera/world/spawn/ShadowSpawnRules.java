package com.github.limingzxc.mitenewera.world.spawn;

/** WORLD-010 height filter for a Shadow already selected from the Overworld spawn table. */
public final class ShadowSpawnRules {

    private ShadowSpawnRules() {}

    public static boolean passesOverworldHeight(int y, boolean bloodMoonNight, boolean desertBiome) {
        return y <= 32 || (bloodMoonNight && desertBiome);
    }
}
