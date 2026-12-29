package com.github.limingzxc.mitenewera.world;

/** DIFF-S-051/052/056. Unknown rules still belong to their Forge provider. */
public final class OrdinaryPreset {

    private OrdinaryPreset() {}

    public static Boolean forcedRule(String name) {
        switch (name) {
            case "keepInventory":
                return Boolean.FALSE;
            case "doFireTick":
            case "mobGriefing":
            case "doMobSpawning":
            case "doMobLoot":
            case "doTileDrops":
            case "commandBlockOutput":
            case "naturalRegeneration":
            case "doDaylightCycle":
                return Boolean.TRUE;
            default:
                return null;
        }
    }

    /** DIFF-W-020. The shared iron milestone is outside the copper-pick route. */
    public static boolean villageEligible(int day, int conditions) {
        return day >= 60 && conditions >= 16;
    }
}
