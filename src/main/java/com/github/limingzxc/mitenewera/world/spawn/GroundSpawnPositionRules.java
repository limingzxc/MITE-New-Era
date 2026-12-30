package com.github.limingzxc.mitenewera.world.spawn;

/** WORLD-011 initial position check for ordinary ground spawn candidates. */
public final class GroundSpawnPositionRules {

    private GroundSpawnPositionRules() {}

    /**
     * Both flags describe the candidate position itself. A pass leaves the block
     * below and all remaining spawn checks to the caller.
     */
    public static boolean passesInitialCheck(int y, boolean isLava, boolean isFullSolidStandardCube) {
        return y >= 1 && !isLava && !isFullSolidStandardCube;
    }
}
