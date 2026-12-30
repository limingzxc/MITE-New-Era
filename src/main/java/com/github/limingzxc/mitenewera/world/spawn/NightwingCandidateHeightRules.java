package com.github.limingzxc.mitenewera.world.spawn;

import java.util.Objects;

import com.github.limingzxc.mitenewera.world.time.WorldClockSnapshot;

/** WORLD-010 height filter for an already selected Nightwing candidate. */
public final class NightwingCandidateHeightRules {

    private NightwingCandidateHeightRules() {}

    public enum Result {
        NOT_APPLICABLE,
        ELIGIBLE,
        REJECTED
    }

    /** ELIGIBLE passes only the height check. */
    public static Result evaluate(WorldClockSnapshot snapshot, int y) {
        Objects.requireNonNull(snapshot, "snapshot");
        if (snapshot.getDimensionId() != 0) {
            return Result.NOT_APPLICABLE;
        }

        boolean passes = y <= 32 || snapshot.isBloodMoon(true);
        return passes ? Result.ELIGIBLE : Result.REJECTED;
    }
}
