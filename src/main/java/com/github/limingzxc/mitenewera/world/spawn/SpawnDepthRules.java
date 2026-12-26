package com.github.limingzxc.mitenewera.world.spawn;

import com.github.limingzxc.mitenewera.world.weather.BiomeClimate;

/** WORLD-010. Checks only the height of a candidate already drawn from an overworld spawn table. */
public final class SpawnDepthRules {

    private SpawnDepthRules() {}

    public enum Candidate {
        GHOUL,
        WIGHT
    }

    public static boolean allowsOverworld(Candidate candidate, int y, boolean bloodMoonNight, BiomeClimate climate) {
        if (candidate == null || climate == null || climate == BiomeClimate.UNDERWORLD) {
            throw new IllegalArgumentException("An overworld candidate and climate are required");
        }
        switch (candidate) {
            case GHOUL:
                return y <= 56 || bloodMoonNight;
            case WIGHT:
                return y <= 48 || (bloodMoonNight && climate.isFreezing());
            default:
                throw new IllegalArgumentException("Unknown candidate");
        }
    }
}
