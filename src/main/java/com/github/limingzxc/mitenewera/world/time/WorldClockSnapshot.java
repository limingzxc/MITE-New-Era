package com.github.limingzxc.mitenewera.world.time;

/** A sampled host clock. Vanilla's daylight clock remains visible but does not drive R196 queries. */
public final class WorldClockSnapshot {

    private final long rawAge;
    private final long vanillaDaylightTime;
    private final int dimensionId;

    public WorldClockSnapshot(long rawAge, long vanillaDaylightTime, int dimensionId) {
        this.rawAge = rawAge;
        this.vanillaDaylightTime = vanillaDaylightTime;
        this.dimensionId = dimensionId;
    }

    public long getRawAge() {
        return rawAge;
    }

    public long getVanillaDaylightTime() {
        return vanillaDaylightTime;
    }

    public int getDimensionId() {
        return dimensionId;
    }

    public int getRawTimeOfDay() {
        return WorldClockRules.rawTimeOfDay(rawAge);
    }

    public int getAdjustedTimeOfDay() {
        return WorldClockRules.adjustedTimeOfDay(rawAge);
    }

    public int getDayOfWorld() {
        return WorldClockRules.dayOfWorld(rawAge);
    }

    public long getMoonEventDay() {
        return WorldClockRules.moonEventDay(rawAge);
    }

    public int getMoonPhase() {
        return WorldClockRules.moonPhase(rawAge);
    }

    public float getMoonPhaseFactor() {
        return WorldClockRules.moonPhaseFactor(getMoonPhase());
    }

    public boolean isDaytime() {
        return WorldClockRules.isDaytime(rawAge);
    }

    /** The original instance blood/blue queries explicitly require the overworld. */
    public boolean isBloodMoon(boolean nightOnly) {
        return dimensionId == 0 && WorldClockRules.isBloodMoon(rawAge, nightOnly);
    }

    public boolean isBlueMoon(boolean nightOnly) {
        return dimensionId == 0 && WorldClockRules.isBlueMoon(rawAge, nightOnly);
    }

    /** Original harvest/moon-dog instance methods delegate to the pure date predicate. */
    public boolean isHarvestMoon(boolean nightOnly) {
        return WorldClockRules.isHarvestMoon(rawAge, nightOnly);
    }

    public boolean isMoonDog(boolean nightOnly) {
        return WorldClockRules.isMoonDog(rawAge, nightOnly);
    }
}
