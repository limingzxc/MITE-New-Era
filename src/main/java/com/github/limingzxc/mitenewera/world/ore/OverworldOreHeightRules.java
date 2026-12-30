package com.github.limingzxc.mitenewera.world.ore;

import java.util.function.DoubleSupplier;

/** WORLD-015: integer starting Y for a single Overworld vein. */
public final class OverworldOreHeightRules {

    private OverworldOreHeightRules() {}

    private enum Distribution {
        HIGH,
        LOW,
        COPPER,
        MEAN
    }

    public enum Resource {

        DIRT(32, 128, Distribution.HIGH),
        GRAVEL(24, 128, Distribution.HIGH),
        COAL(16, 96, Distribution.HIGH),
        COPPER(0, 128, Distribution.COPPER),
        SILVER(0, 96, Distribution.LOW),
        GOLD(0, 48, Distribution.LOW),
        IRON(0, 64, Distribution.LOW),
        MITHRIL(0, 32, Distribution.LOW),
        SILVERFISH_STONE(0, 24, Distribution.LOW),
        REDSTONE(0, 24, Distribution.LOW),
        DIAMOND(0, 32, Distribution.LOW),
        LAPIS(8, 40, Distribution.MEAN);

        private final int min;
        private final int max;
        private final Distribution distribution;

        Resource(int min, int max, Distribution distribution) {
            this.min = min;
            this.max = max;
            this.distribution = distribution;
        }
    }

    /** Supply independent uniform draws in [0,1). Both integer endpoints are reachable. */
    public static int sample(Resource resource, DoubleSupplier random) {
        if (resource == null || random == null) {
            throw new IllegalArgumentException("Resource and random source are required");
        }
        double r = relativeHeight(resource.distribution, random);
        return resource.min + (int) (r * (resource.max - resource.min + 1));
    }

    private static double relativeHeight(Distribution distribution, DoubleSupplier random) {
        if (distribution == Distribution.MEAN) return (draw(random) + draw(random)) / 2;
        if (distribution == Distribution.COPPER) {
            // WORLD-015 specifies equal odds. Using the lower half for the upper band is a local convention.
            if (draw(random) < .5) return draw(random) * .6 + .4;
            distribution = Distribution.LOW;
        }
        while (true) {
            double r = draw(random);
            double u = draw(random);
            if (distribution == Distribution.HIGH ? r > u : r < u) return r;
        }
    }

    private static double draw(DoubleSupplier random) {
        double value = random.getAsDouble();
        if (!(value >= 0 && value < 1)) throw new IllegalArgumentException("Random draw must be in [0,1)");
        return value;
    }
}
