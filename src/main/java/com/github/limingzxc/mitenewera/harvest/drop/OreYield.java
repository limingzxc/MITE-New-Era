package com.github.limingzxc.mitenewera.harvest.drop;

import java.util.Random;

/** GATHER-003. Only ores that drop their own block lose Fortune after placement. */
public final class OreYield {

    public static final int NATURAL = 0;
    public static final int PLACED = 1;

    private OreYield() {}

    /** The base unit is retained. The second selection is separate from Forge's drop-event chance. */
    public static int units(boolean dropsItself, int metadata, int fortune, Random rng) {
        if (fortune <= 0 || dropsItself && metadata != NATURAL) return 1;
        float chance = 1f + .1f * fortune;
        return rng.nextFloat() < chance - 1f ? 2 : 1;
    }
}
