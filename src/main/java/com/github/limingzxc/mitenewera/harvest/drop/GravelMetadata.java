package com.github.limingzxc.mitenewera.harvest.drop;

/** DIFF-W-068 / DIFF-W-125. Only the Nether variant has a distinct portable form in this port. */
public final class GravelMetadata {

    private static final int NETHER = 2;

    private GravelMetadata() {}

    public static int portable(int metadata) {
        return metadata == NETHER ? NETHER : 0;
    }

    static GravelDropRules.Decision harvest(int metadata, int fortune, GravelDropRules.RandomSource random) {
        return GravelDropRules
            .evaluate(new GravelDropRules.Facts(metadata, true, false, metadata == NETHER, fortune), random);
    }
}
