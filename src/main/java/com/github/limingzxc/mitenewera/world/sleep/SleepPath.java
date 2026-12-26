package com.github.limingzxc.mitenewera.world.sleep;

import java.util.function.IntPredicate;

/** DIFF-W-129. Distances use the integer path endpoint and bed coordinates. */
final class SleepPath {

    private SleepPath() {}

    /** Inspect the last eight nodes in travel order. A missing route has no arrival index. */
    static int arrival(int length, long dx, long dy, long dz, IntPredicate visible) {
        if (length < 0 || visible == null) throw new IllegalArgumentException("Invalid sleep path");
        if (length == 0 || dx < -1
            || dx > 1
            || dy < -1
            || dy > 1
            || dz < -1
            || dz > 1
            || dx * dx + dy * dy + dz * dz > 2) return -1;
        int first = Math.max(0, length - 8);
        for (int i = first; i < length; i++) {
            if (visible.test(i)) return i;
        }
        return first;
    }
}
