package com.github.limingzxc.mitenewera.world.spawn;

import java.util.Objects;

import com.github.limingzxc.mitenewera.world.time.WorldClockSnapshot;

/** WORLD-010 candidates sharing the same overworld height limit, even on blood moon nights. */
public enum FixedHeightCandidate {

    DEMON_SPIDER,
    PHASE_SPIDER,
    HELLHOUND;

    public enum Result {
        NOT_APPLICABLE,
        ELIGIBLE,
        REJECTED
    }

    /** ELIGIBLE means only that this candidate passes the height check. */
    public Result evaluate(WorldClockSnapshot snapshot, int y) {
        Objects.requireNonNull(snapshot, "snapshot");
        if (snapshot.getDimensionId() != 0) {
            return Result.NOT_APPLICABLE;
        }
        return y <= 32 ? Result.ELIGIBLE : Result.REJECTED;
    }
}
