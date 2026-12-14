package com.github.limingzxc.mitenewera.world.spawn;

/** WORLD-010 additional habitat check for an already selected overworld WoodSpider. */
public final class WoodSpiderHabitatRules {

    private WoodSpiderHabitatRules() {}

    public static boolean passesOverworldFilter(boolean skyVisible, boolean woodOrLeavesAbove, boolean woodWithinRadius,
        boolean leavesInAreaAbove) {
        return (skyVisible || woodOrLeavesAbove) && woodWithinRadius && leavesInAreaAbove;
    }
}
