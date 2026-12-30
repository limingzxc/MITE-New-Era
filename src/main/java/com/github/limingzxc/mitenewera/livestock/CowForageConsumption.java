package com.github.limingzxc.mitenewera.livestock;

import java.util.function.IntUnaryOperator;

/** ADV-017: one given block during a cow's wellness food check. */
public final class CowForageConsumption {

    private static final int TICKET_COUNT = 100;

    private CowForageConsumption() {}

    /** The caller supplies a uniform draw in [0, bound). Only eligible forage consumes a draw. */
    public static boolean requestsDestruction(LivestockForageBlock block, double height, int dx, int dy, int dz,
        IntUnaryOperator nextInt) {
        if (!block.isFoodFor(LivestockBreedingRules.COW, height, dx, dy, dz)) {
            return false;
        }
        int ticket = nextInt.applyAsInt(TICKET_COUNT);
        if (ticket < 0 || ticket >= TICKET_COUNT) {
            throw new IllegalArgumentException("Forage draw must be in [0, 100)");
        }
        return ticket == 0;
    }
}
