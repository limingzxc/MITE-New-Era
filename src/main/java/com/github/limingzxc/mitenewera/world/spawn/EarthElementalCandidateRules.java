package com.github.limingzxc.mitenewera.world.spawn;

import java.util.Objects;

import com.github.limingzxc.mitenewera.world.spawn.EarthElementalSpawnRules.Ground;
import com.github.limingzxc.mitenewera.world.time.WorldClockSnapshot;

/** WORLD-010 and COMBAT-010 for an Earth Elemental already selected for natural spawning. */
public final class EarthElementalCandidateRules {

    private EarthElementalCandidateRules() {}

    public enum Result {
        NOT_APPLICABLE,
        ELIGIBLE,
        TOO_HIGH,
        INVALID_GROUND,
        BOTH_FAILED
    }

    /** ELIGIBLE covers only height and ground. The Overworld limit also applies on blood moon nights. */
    public static Result evaluate(WorldClockSnapshot snapshot, int y, Ground ground) {
        Objects.requireNonNull(snapshot, "snapshot");
        if (snapshot.getDimensionId() != 0) {
            return Result.NOT_APPLICABLE;
        }

        boolean validGround = EarthElementalSpawnRules.passesNaturalSpawnGround(ground);
        if (y > 40) {
            return validGround ? Result.TOO_HIGH : Result.BOTH_FAILED;
        }
        return validGround ? Result.ELIGIBLE : Result.INVALID_GROUND;
    }
}
