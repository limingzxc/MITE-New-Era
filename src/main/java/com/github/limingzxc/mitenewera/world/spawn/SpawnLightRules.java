package com.github.limingzxc.mitenewera.world.spawn;

import java.util.Random;

import com.github.limingzxc.mitenewera.world.time.WorldClockSnapshot;

/** WORLD-009. Outdoor chunk decisions and an individual candidate's light test have separate scopes. */
public final class SpawnLightRules {

    private SpawnLightRules() {}

    public static boolean skipChunk(WorldClockSnapshot clock, boolean outdoors, boolean undead, Random random) {
        if (!outdoors) return false;
        if (clock.isDaytime()) return undead;
        return random.nextInt(nightBound(clock)) != 0;
    }

    private static int nightBound(WorldClockSnapshot clock) {
        if (clock.isBlueMoon(true)) return 54;
        if (clock.isBloodMoon(true)) return 2;
        if (clock.getMoonPhase() == 0) return 3;
        if (clock.getMoonPhase() == 4) return 6;
        return 4;
    }

    /** The caller resolves exposure and supplies the final light value after any weather correction. */
    public static boolean passesLight(int storedSky, int blockLight, boolean exposed, Random random) {
        if (storedSky < 0 || storedSky > 15 || blockLight < 0 || blockLight > 15) {
            throw new IllegalArgumentException("Light must be between 0 and 15");
        }
        if (storedSky > random.nextInt(32)) return false;
        return blockLight <= random.nextInt(exposed ? 8 : 5);
    }
}
