package com.github.limingzxc.mitenewera.world.time;

/** Read-only WORLD-001..003 calculations from an unadjusted dimension age, in ticks. */
public final class WorldClockRules {

    public static final long TICKS_PER_DAY = 24000L;
    public static final int DISPLAY_OFFSET = 6000;
    public static final int SLEEP_TIME = 21000;
    public static final long EIGHT_DAYS = 192000L;

    private static final float[] PHASE_FACTORS = { 1.0f, .75f, .5f, .25f, 0.0f, .25f, .5f, .75f };

    private WorldClockRules() {}

    /** Java remainder is intentional: negative ages are not normalized into a positive day. */
    public static int rawTimeOfDay(long rawAge) {
        return (int) (rawAge % TICKS_PER_DAY);
    }

    public static int adjustedTimeOfDay(long rawAge) {
        return (rawTimeOfDay(rawAge) + DISPLAY_OFFSET) % (int) TICKS_PER_DAY;
    }

    /** Preserve the source's long addition, truncating division, int narrowing, then int addition. */
    public static int dayOfWorld(long rawAge) {
        return (int) ((rawAge + DISPLAY_OFFSET) / TICKS_PER_DAY) + 1;
    }

    /** The unadjusted event bucket N; it differs from the displayed day D. */
    public static long moonEventDay(long rawAge) {
        return rawAge / TICKS_PER_DAY + 1L;
    }

    /** The source narrows to int before taking the remainder. */
    public static int moonPhase(long rawAge) {
        return (int) moonEventDay(rawAge) % PHASE_FACTORS.length;
    }

    /** Only the eight documented indices define a factor; callers must not silently normalize them. */
    public static float moonPhaseFactor(int phase) {
        if (phase < 0 || phase >= PHASE_FACTORS.length) {
            throw new IllegalArgumentException("Moon phase has no documented factor: " + phase);
        }
        return PHASE_FACTORS[phase];
    }

    public static boolean isDaytime(long rawAge) {
        int adjusted = adjustedTimeOfDay(rawAge);
        return adjusted > 5000 && adjusted < 19000;
    }

    /** Pure date predicate; dimension eligibility belongs to the WorldClockSnapshot query. */
    public static boolean isBlueMoon(long rawAge, boolean nightOnly) {
        return moonEventDay(rawAge) % 128L == 0L && (!nightOnly || !isDaytime(rawAge));
    }

    public static boolean isBloodMoon(long rawAge, boolean nightOnly) {
        long day = moonEventDay(rawAge);
        return day % 32L == 0L && day % 128L != 0L && (!nightOnly || !isDaytime(rawAge));
    }

    /** The offset is evaluated before both the event bucket and optional night check. */
    public static boolean isHarvestMoon(long rawAge, boolean nightOnly) {
        return isBloodMoon(rawAge + EIGHT_DAYS, nightOnly);
    }

    public static boolean isMoonDog(long rawAge, boolean nightOnly) {
        return isBlueMoon(rawAge + EIGHT_DAYS, nightOnly);
    }
}
