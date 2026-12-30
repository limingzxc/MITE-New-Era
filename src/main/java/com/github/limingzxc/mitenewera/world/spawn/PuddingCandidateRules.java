package com.github.limingzxc.mitenewera.world.spawn;

import java.util.Objects;

import com.github.limingzxc.mitenewera.world.time.WorldClockSnapshot;

/** WORLD-010 height and stone checks for an already selected Pudding candidate. */
public final class PuddingCandidateRules {

    private PuddingCandidateRules() {}

    public enum Result {
        NOT_APPLICABLE,
        ELIGIBLE,
        REJECTED
    }

    /**
     * The caller supplies both known stone facts. ELIGIBLE passes only this filter.
     * Blood moon nights have the same height and stone requirements.
     */
    public static Result evaluate(WorldClockSnapshot snapshot, int y, boolean stoneBelow, boolean stoneDetectedAbove) {
        Objects.requireNonNull(snapshot, "snapshot");
        if (snapshot.getDimensionId() != 0) {
            return Result.NOT_APPLICABLE;
        }

        return y <= 24 && stoneBelow && stoneDetectedAbove ? Result.ELIGIBLE : Result.REJECTED;
    }
}
