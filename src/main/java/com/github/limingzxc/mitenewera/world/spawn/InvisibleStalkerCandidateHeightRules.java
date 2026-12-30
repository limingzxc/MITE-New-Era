package com.github.limingzxc.mitenewera.world.spawn;

import java.util.Objects;

import com.github.limingzxc.mitenewera.world.time.WorldClockSnapshot;

/** WORLD-010 height filter for an already selected InvisibleStalker, including on blood moon nights. */
public final class InvisibleStalkerCandidateHeightRules {

    private InvisibleStalkerCandidateHeightRules() {}

    public enum Result {
        NOT_APPLICABLE,
        ELIGIBLE,
        REJECTED
    }

    /** ELIGIBLE means only that the candidate passes the overworld height check. */
    public static Result evaluate(WorldClockSnapshot snapshot, int y) {
        Objects.requireNonNull(snapshot, "snapshot");
        if (snapshot.getDimensionId() != 0) {
            return Result.NOT_APPLICABLE;
        }
        return y <= 40 ? Result.ELIGIBLE : Result.REJECTED;
    }
}
