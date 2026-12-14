package com.github.limingzxc.mitenewera.livestock;

/** ADV-016 crowding for a single livestock entity. */
public final class LivestockCrowdingRules {

    private LivestockCrowdingRules() {}

    @FunctionalInterface
    public interface EntityLivingQuery {

        /** Counts EntityLiving of any species in this animal's bounding box expanded by the given amounts. */
        int countInExpandedOwnBox(double x, double y, double z);
    }

    public static boolean isCrowded(boolean outdoors, EntityLivingQuery query) {
        return !outdoors || query.countInExpandedOwnBox(2, .5, 2) > 2;
    }
}
