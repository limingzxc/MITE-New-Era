package com.github.limingzxc.mitenewera.world.spawn;

import java.util.Objects;

import com.github.limingzxc.mitenewera.world.time.WorldClockSnapshot;

/** WORLD-001..003 and WORLD-010 height filter for an already selected Shadow candidate. */
public final class ShadowCandidateHeightRules {

    private ShadowCandidateHeightRules() {}

    public enum Result {
        NOT_APPLICABLE,
        ELIGIBLE,
        REJECTED
    }

    /** ELIGIBLE passes only the height check. No height rule is assumed outside the Overworld. */
    public static Result evaluate(WorldClockSnapshot snapshot, int y, boolean desertBiome) {
        Objects.requireNonNull(snapshot, "snapshot");
        if (snapshot.getDimensionId() != 0) {
            return Result.NOT_APPLICABLE;
        }

        boolean passes = ShadowSpawnRules.passesOverworldHeight(y, snapshot.isBloodMoon(true), desertBiome);
        return passes ? Result.ELIGIBLE : Result.REJECTED;
    }
}
