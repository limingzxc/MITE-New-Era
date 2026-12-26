package com.github.limingzxc.mitenewera.harvest.drop;

import java.util.function.IntUnaryOperator;

/** GATHER-002. Fortune changes neither the chance nor the size of the single seed candidate. */
final class TallGrassSeeds {

    private TallGrassSeeds() {}

    static boolean drops(int subtype, boolean playerHarvest, IntUnaryOperator nextInt) {
        return playerHarvest && subtype == 1 && nextInt.applyAsInt(5) == 0;
    }
}
