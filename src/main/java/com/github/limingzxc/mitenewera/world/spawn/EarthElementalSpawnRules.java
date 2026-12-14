package com.github.limingzxc.mitenewera.world.spawn;

/** COMBAT-010 ground requirement for an Earth Elemental natural spawn candidate. */
public final class EarthElementalSpawnRules {

    private EarthElementalSpawnRules() {}

    /** Exact block kind directly below the candidate. Unlisted kinds belong to OTHER. */
    public enum Ground {
        STONE,
        OBSIDIAN,
        NETHERRACK,
        END_STONE,
        COBBLESTONE,
        OTHER
    }

    /** A pass leaves all other spawn checks to the caller. */
    public static boolean passesNaturalSpawnGround(Ground ground) {
        return ground == Ground.STONE || ground == Ground.OBSIDIAN
            || ground == Ground.NETHERRACK
            || ground == Ground.END_STONE;
    }
}
