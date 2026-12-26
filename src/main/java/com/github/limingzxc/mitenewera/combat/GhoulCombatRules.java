package com.github.limingzxc.mitenewera.combat;

/** COMBAT-008. A killing, absorbed, or rejected hit does not apply the ghoul's control effect. */
public final class GhoulCombatRules {

    private GhoulCombatRules() {}

    public static boolean shouldApplySlowness(boolean hitAccepted, float healthBefore, float healthAfter,
        boolean targetAlive) {
        return hitAccepted && targetAlive && healthAfter < healthBefore;
    }

    /** Provisional project safeguard. COMBAT-008 establishes animal hunting but specifies no age or taming filter. */
    public static boolean canPreyUpon(boolean adult, boolean tamed) {
        return adult && !tamed;
    }
}
