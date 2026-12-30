package com.github.limingzxc.mitenewera.livestock;

/** ADV-017: hand-feeding eligibility for an item already classified by the caller. */
public enum LivestockHandFeedItem {

    WHEAT,
    SEEDS,
    CARROT,
    BROWN_MUSHROOM,
    GRASS,
    TALL_GRASS,
    PLANT_YELLOW,
    OTHER;

    public boolean isAcceptedBy(LivestockBreedingRules species) {
        switch (species) {
            case COW:
            case SHEEP:
                return this == WHEAT;
            case CHICKEN:
                return this == SEEDS;
            case PIG:
                return this == CARROT || this == BROWN_MUSHROOM;
            default:
                return false;
        }
    }
}
