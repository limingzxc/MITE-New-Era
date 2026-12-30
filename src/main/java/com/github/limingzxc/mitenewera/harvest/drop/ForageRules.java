package com.github.limingzxc.mitenewera.harvest.drop;

import java.util.Random;

/** R196 BlockLeaves#dropBlockAsEntityItem and GATHER-002. Rolls are conditional, never independent loot pools. */
public final class ForageRules {

    public enum Drop {
        NONE,
        SAPLING,
        STICK,
        APPLE,
        ORANGE,
        BANANA,
        SEEDS
    }

    private ForageRules() {}

    public static Drop leaves(int meta, boolean swamp, boolean jungle, Random rng) {
        if ((meta & 4) != 0 || (swamp && rng.nextInt(2) == 0)) return Drop.NONE;
        if (rng.nextFloat() < .01f) return Drop.SAPLING;
        if (rng.nextFloat() < .05f) return Drop.STICK;
        int species = meta & 3;
        if ((species == 0 || species == 3) && rng.nextFloat() < .005f)
            return species == 3 ? Drop.BANANA : jungle ? Drop.ORANGE : Drop.APPLE;
        return Drop.NONE;
    }

    public static Drop grass(int meta, boolean player, Random rng) {
        return player && meta == 1 && rng.nextFloat() < .2f ? Drop.SEEDS : Drop.NONE;
    }
}
