package com.github.limingzxc.mitenewera.production.kiln;

/** P17. The host supplies the output count on each side of a committed extraction. */
final class KilnReward {

    private final int perItem;

    KilnReward(int perItem) {
        if (perItem < 0 || perItem > Short.MAX_VALUE) throw new IllegalArgumentException("Invalid orb value");
        this.perItem = perItem;
    }

    int experience(int before, int after) {
        if (before > KilnSmelting.OUTPUT_LIMIT || after < 0 || after > before) {
            throw new IllegalArgumentException("Invalid kiln extraction");
        }
        return (before - after) * perItem;
    }

    static double orbMotion(double initial) {
        return initial * .2D;
    }
}
