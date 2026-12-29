package com.github.limingzxc.mitenewera.world.agriculture;

import java.util.Random;

/** FARM-001 and FARM-003..007. Metadata represents two independent fields in both layers. */
public final class WheatRules {

    private WheatRules() {}

    public interface Field {

        /** -1 for any other block, otherwise the farmland metadata. */
        int soil(int dx, int dz);

        boolean wheat(int dx, int dz);
    }

    public enum Change {
        NONE,
        GROW,
        GROW_USE_FERTILIZER,
        BLIGHT,
        INFECT_NEIGHBOR,
        DIE,
        DROP
    }

    public enum Yield {
        NONE,
        SEED,
        WHEAT
    }

    public static int weather(int soil, boolean water, boolean rain, float temperature, boolean humid, Random random) {
        if (water) return soil | 7;
        int wet = soil & 7;
        if (rain) return wet < 7 ? soil + 1 : soil;
        if (wet > 0 && random.nextFloat() < Math.max(temperature - .15f - (humid ? .5f : 0), 0)) return soil - 1;
        return soil;
    }

    public static float temperatureFactor(float temperature) {
        return Math.max(0, 1 - Math.max(0, Math.max(.8f - temperature, temperature - 1.2f)));
    }

    public static float blightChance(float temperature, boolean humid, int light) {
        float delta = Math.max(0, Math.max(1 - temperature, temperature - 1.2f));
        return .0005f * Math.max((1 - delta) * (humid ? 1.5f : 1), 0) * (1 - light / 16f);
    }

    public static float growth(Field field, float temperature) {
        int center = field.soil(0, 0);
        if (center < 0 || (center & 7) == 0) return 0;
        float rate = 4;
        boolean diagonal = false;
        int dx = 0, dz = 0, neighbors = 0;
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            if (x == 0 && z == 0) continue;
            int soil = field.soil(x, z);
            if (soil >= 0) rate += soil > 0 ? .75f : .25f;
            if (!field.wheat(x, z)) continue;
            if (x != 0 && z != 0) diagonal = true;
            else {
                neighbors++;
                dx += x;
                dz += z;
            }
        }
        // When an opposite pair cancels one axis, a third cardinal neighbor still crowds the crop.
        if (diagonal || neighbors > 2 || dx != 0 && dz != 0) rate /= 2;
        if ((center & 8) != 0) rate *= 1.5f;
        float proximity = neighbors == 0 ? .5f : 1f;
        if (neighbors == 1 && !field.wheat(2 * dx, 2 * dz)
            && !field.wheat(dx - dz, dz + dx)
            && !field.wheat(dx + dz, dz - dx)) proximity = .75f;
        return rate * temperatureFactor(temperature) * .25f * proximity;
    }

    public static Change tick(int meta, float rate, boolean nearbyWater, float temperature, boolean humid, int light,
        boolean bloodNight, boolean exposedInSinglePlayer, Random random) {
        if (rate == 0 && !nearbyWater) {
            if (random.nextFloat() >= .05f) return Change.NONE;
            return (meta & 7) == 7 ? Change.DROP : Change.DIE;
        }
        if ((meta & 8) != 0) {
            if (random.nextInt(64) == 0) return Change.DIE;
            return random.nextBoolean() ? Change.NONE : Change.INFECT_NEIGHBOR;
        }
        if (bloodNight && random.nextFloat() < .25f && exposedInSinglePlayer) return Change.BLIGHT;
        if (random.nextFloat() < blightChance(temperature, humid, light)) return Change.BLIGHT;
        if (light != 15 || rate <= 0 || meta == 7 || random.nextInt((int) (25 / rate) + 1) != 0) return Change.NONE;
        return random.nextInt(256) == 0 ? Change.GROW_USE_FERTILIZER : Change.GROW;
    }

    public static Yield harvest(int meta) {
        return meta == 0 ? Yield.SEED : meta == 7 ? Yield.WHEAT : Yield.NONE;
    }
}
