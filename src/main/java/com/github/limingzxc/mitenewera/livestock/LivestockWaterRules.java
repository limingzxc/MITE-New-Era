package com.github.limingzxc.mitenewera.livestock;

/** ADV-017 environmental drinking water at one position relative to the animal. */
public final class LivestockWaterRules {

    private LivestockWaterRules() {}

    /** The caller supplies the observed block kind and whether a cauldron contains water. */
    public enum Source {
        WATER,
        SNOW,
        SNOW_BLOCK,
        EMPTY_CAULDRON,
        CAULDRON_WITH_WATER,
        OTHER
    }

    /**
     * Bottom face facts refer to the block immediately above the candidate.
     * Only cauldrons use top and eye Y coordinates, both measured from the same origin.
     */
    public static boolean isDrinkable(int dx, int dy, int dz, double height, boolean flatBottomAbove,
        boolean solidBottomAbove, Source source, double cauldronTopY, double eyeY) {
        boolean inRange = dx >= -1 && dx <= 1 && dz >= -1 && dz <= 1 && dy >= -1 && dy <= Math.floor(height);
        if (!inRange || (flatBottomAbove && solidBottomAbove)) {
            return false;
        }
        switch (source) {
            case WATER:
            case SNOW:
            case SNOW_BLOCK:
                return true;
            case CAULDRON_WITH_WATER:
                return cauldronTopY < eyeY;
            default:
                return false;
        }
    }
}
