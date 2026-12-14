package com.github.limingzxc.mitenewera.world.spawn;

import java.util.Objects;

import com.github.limingzxc.mitenewera.world.time.WorldClockSnapshot;

/** WORLD-010 height filter for an already selected VampireBat candidate. */
public final class VampireBatCandidateHeightRules {

    private VampireBatCandidateHeightRules() {}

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

        return y <= 48 || snapshot.isBloodMoon(true) ? Result.ELIGIBLE : Result.REJECTED;
    }
}
