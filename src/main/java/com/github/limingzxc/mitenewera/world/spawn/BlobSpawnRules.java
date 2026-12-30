package com.github.limingzxc.mitenewera.world.spawn;

/** WORLD-010 height and overhead stone checks for an already selected Blob candidate. */
public final class BlobSpawnRules {

    private BlobSpawnRules() {}

    public enum Result {
        NOT_APPLICABLE,
        ELIGIBLE,
        REJECTED
    }

    /** ELIGIBLE passes only these two checks. The caller supplies the stone detection result. */
    public static Result evaluate(int dimensionId, int y, boolean stoneDetectedAbove) {
        if (dimensionId != 0) {
            return Result.NOT_APPLICABLE;
        }

        return y <= 40 && stoneDetectedAbove ? Result.ELIGIBLE : Result.REJECTED;
    }
}
