package com.github.limingzxc.mitenewera.brewing;

/** ADV-006 duration after a positive effect match, before any target-dependent adjustment. */
public final class PotionDurationRules {

    private static final int SPLASH_BIT = 0x4000;

    private PotionDurationRules() {}

    /**
     * Timed effects require a nonnegative shift and a finite, nonnegative factor. The isolated API
     * treats shifts as mathematical shifts and checks the int range only on the final tick count.
     */
    public static int rawTicks(int r, boolean instant, int amplifier, double effectiveness, int potionBits) {
        if (r <= 0) {
            throw new IllegalArgumentException("A positive effect match is required");
        }
        if (instant) {
            return 1;
        }
        if (amplifier < 0 || !Double.isFinite(effectiveness) || effectiveness < 0.0) {
            throw new IllegalArgumentException("Invalid amplifier or effectiveness");
        }

        long base = 1200L * (3L * r + 2L * (r - 1));
        // Java masks long shift counts, so explicitly handle shifts that discard every bit.
        long shifted = amplifier >= Long.SIZE ? 0 : base >> amplifier;
        long duration = Math.round(shifted * effectiveness);
        if ((potionBits & SPLASH_BIT) != 0) {
            duration = Math.round(duration * 0.75 + 0.5);
        }
        return Math.toIntExact(duration);
    }
}
