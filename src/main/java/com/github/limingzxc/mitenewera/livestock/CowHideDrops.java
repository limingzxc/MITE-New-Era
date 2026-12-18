package com.github.limingzxc.mitenewera.livestock;

import java.util.Random;

/** G03-COW-HIDE. The host already rolled the 0..2 base count before this term. */
public final class CowHideDrops {

    private CowHideDrops() {}

    public static int addend(boolean ordinaryCow, Random random, int lootingBound) {
        return ordinaryCow ? 1 : random.nextInt(lootingBound);
    }
}
