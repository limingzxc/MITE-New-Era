package com.github.limingzxc.mitenewera.world.spawn;

import java.util.function.IntPredicate;

/** WORLD-008. Independent candidate filters, each of which can veto further spawn checks. */
public final class SpawnDistanceRules {

    private SpawnDistanceRules() {}

    /**
     * The caller supplies the special 24-block query separately. The predicate reports a player hit for the
     * requested exclusion radius, including any host-specific eligibility and distance boundary decisions.
     */
    public static boolean passesPlayerDistance(boolean overworldOrUnderworld, boolean specialPlayerWithin24,
        int footBlockLight, int aboveBlockLight, boolean ghast, IntPredicate playerWithin) {
        requireBlockLight(footBlockLight);
        requireBlockLight(aboveBlockLight);
        boolean reduced = overworldOrUnderworld && specialPlayerWithin24 && footBlockLight == 0 && aboveBlockLight == 0;
        if (playerWithin.test(reduced ? 8 : 24)) return false;
        return !ghast || !playerWithin.test(48);
    }

    /** The squared distance to the world spawn includes the vertical axis. */
    public static boolean passesWorldSpawnDistance(double distanceSquared) {
        if (!Double.isFinite(distanceSquared) || distanceSquared < 0) {
            throw new IllegalArgumentException("Invalid squared distance to world spawn");
        }
        return distanceSquared >= 576;
    }

    /** Use sky brightness at the candidate's eyes, independently of the outdoor probability check. */
    public static boolean passesBlueMoonLight(boolean blueMoonNight, double eyeSkyLight) {
        if (!Double.isFinite(eyeSkyLight) || eyeSkyLight < 0) {
            throw new IllegalArgumentException("Invalid eye sky light");
        }
        return !blueMoonNight || eyeSkyLight == 0;
    }

    private static void requireBlockLight(int level) {
        if (level < 0 || level > 15) throw new IllegalArgumentException("Invalid block light");
    }
}
