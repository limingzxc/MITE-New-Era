package com.github.limingzxc.mitenewera.world.spawn;

import java.util.Objects;

import com.github.limingzxc.mitenewera.world.time.WorldClockSnapshot;

/** WORLD-010 height filter for an already selected Wight candidate. */
public final class WightCandidateHeightRules {

    private WightCandidateHeightRules() {}

    public enum Result {
        NOT_APPLICABLE,
        ELIGIBLE,
        REJECTED
    }

    /** ELIGIBLE passes only the height check. The caller supplies the frozen biome fact. */
    public static Result evaluate(WorldClockSnapshot snapshot, int y, boolean frozenBiome) {
        Objects.requireNonNull(snapshot, "snapshot");
        if (snapshot.getDimensionId() != 0) {
            return Result.NOT_APPLICABLE;
        }

        boolean passes = y <= 48 || (frozenBiome && snapshot.isBloodMoon(true));
        return passes ? Result.ELIGIBLE : Result.REJECTED;
    }
}
