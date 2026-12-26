package com.github.limingzxc.mitenewera.production.kiln;

/** SMELT-001. Only the two coal variants may enter the trial cobblestone kiln. */
public enum FurnaceFuel {

    CHARCOAL(1, 1600),
    COAL(2, 1600),
    LAVA_BUCKET(3, 3200),
    BLAZE_ROD(4, 2400);

    public final int heat;
    public final int burnTicks;

    FurnaceFuel(int heat, int burnTicks) {
        this.heat = heat;
        this.burnTicks = burnTicks;
    }
}
