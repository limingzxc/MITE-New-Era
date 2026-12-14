package com.github.limingzxc.mitenewera.world.spawn;

import java.util.Objects;

import com.github.limingzxc.mitenewera.world.time.WorldClockSnapshot;

/** WORLD-010 height and stone checks for an already selected Ooze candidate. */
public final class OozeCandidateRules {

    private OozeCandidateRules() {}

    public enum Result {
        NOT_APPLICABLE,
        ELIGIBLE,
        REJECTED
    }

    /**
     * The caller supplies both known stone facts. ELIGIBLE passes only this filter.
     * The Overworld height limit applies even on blood moon nights.
     */
    public static Result evaluate(WorldClockSnapshot snapshot, int y, boolean stoneBelow, boolean stoneDetectedAbove) {
        Objects.requireNonNull(snapshot, "snapshot");
        if (snapshot.getDimensionId() != 0) {
            return Result.NOT_APPLICABLE;
        }

        return y <= 32 && stoneBelow && stoneDetectedAbove ? Result.ELIGIBLE : Result.REJECTED;
    }
}
