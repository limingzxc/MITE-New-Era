package com.github.limingzxc.mitenewera.world.weather;

import java.util.Optional;

import com.github.limingzxc.mitenewera.world.time.WorldClockRules;
import com.github.limingzxc.mitenewera.world.time.WorldClockSnapshot;

/** Pure WORLD-004/005 calculations. Host weather state and random event generation are outside this class. */
public final class WeatherRules {

    public static final float HIGH_HUMIDITY_RAINFALL_THRESHOLD = .85f;
    public static final float FREEZING_TEMPERATURE_THRESHOLD = .15f;
    public static final long BLOOD_MOON_STORM_DURATION_TICKS = 13000L;

    private WeatherRules() {}

    /** The design uses a strict threshold, so exactly .85 is not high humidity. */
    public static boolean isHighHumidity(float rainfall) {
        return rainfall > HIGH_HUMIDITY_RAINFALL_THRESHOLD;
    }

    /** The design includes exactly .15 in the freezing range. */
    public static boolean isFreezing(float temperature) {
        return temperature <= FREEZING_TEMPERATURE_THRESHOLD;
    }

    /**
     * Calculates moonlight brightness, then applies the documented rain interpolation when applicable.
     * Rain strength is caller-supplied and is not clamped or otherwise interpreted here.
     */
    public static float moonlightBrightness(WorldClockSnapshot clock, float rainStrength) {
        if (clock == null) throw new IllegalArgumentException("World clock snapshot is required");

        float brightness;
        if (clock.isBloodMoon(false)) {
            brightness = .6f;
        } else if (clock.isHarvestMoon(false)) {
            brightness = 1.0f;
        } else if (clock.isBlueMoon(false)) {
            brightness = 1.1f;
        } else {
            brightness = clock.getMoonPhaseFactor() * .5f + .75f;
        }

        if (brightness > .75f && rainStrength > 0.0f) {
            return brightness * (1.0f - rainStrength) + .75f * rainStrength;
        }
        return brightness;
    }

    /**
     * Returns the forced storm event for one displayed world day, when that day's event time is a blood moon.
     * This intentionally does not generate the separate random precipitation events.
     */
    public static Optional<BloodMoonStorm> forcedBloodMoonStormForDay(int dayOfWorld) {
        if (dayOfWorld < 1) return Optional.empty();

        long firstTickOfDay = ((long) dayOfWorld - 1L) * WorldClockRules.TICKS_PER_DAY - WorldClockRules.DISPLAY_OFFSET;
        long eventStartTick = firstTickOfDay + WorldClockRules.DISPLAY_OFFSET;
        if (!WorldClockRules.isBloodMoon(eventStartTick, false)) return Optional.empty();

        return Optional.of(new BloodMoonStorm(eventStartTick, BLOOD_MOON_STORM_DURATION_TICKS));
    }

    /** A forced storm's start and documented duration; weather intensity remains a host adapter concern. */
    public static final class BloodMoonStorm {

        private final long startTick;
        private final long durationTicks;

        private BloodMoonStorm(long startTick, long durationTicks) {
            this.startTick = startTick;
            this.durationTicks = durationTicks;
        }

        public long getStartTick() {
            return startTick;
        }

        public long getDurationTicks() {
            return durationTicks;
        }

        /** Project-side half-open interval representation, derived from the documented start and duration. */
        public long getEndTickExclusive() {
            return startTick + durationTicks;
        }
    }
}
