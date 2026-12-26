package com.github.limingzxc.mitenewera.world.weather;

/** WORLD-005. Biome parameters, independent of position, altitude and current precipitation. */
public enum BiomeClimate {

    PLAINS(.8f, .4f),
    DESERT(1.6f, 0),
    FOREST(.7f, .8f),
    TAIGA(.05f, .8f),
    SWAMP(.8f, .9f),
    JUNGLE(1.2f, .9f),
    UNDERWORLD(1f, 0);

    public final float temperature;
    public final float rainfall;

    BiomeClimate(float temperature, float rainfall) {
        this.temperature = temperature;
        this.rainfall = rainfall;
    }

    public boolean isFreezing() {
        return WeatherRules.isFreezing(temperature);
    }

    public boolean isHighHumidity() {
        return WeatherRules.isHighHumidity(rainfall);
    }
}
