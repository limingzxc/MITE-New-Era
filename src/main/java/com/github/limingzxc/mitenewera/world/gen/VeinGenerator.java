package com.github.limingzxc.mitenewera.world.gen;

import java.util.Random;

/** WORLD-014 and WORLD-017. Generates one source chunk in the overworld. */
public final class VeinGenerator {

    private VeinGenerator() {}

    public interface Field {

        /** X/Z are source-local and can cross chunk edges. Unavailable positions must return false. */
        boolean isStone(int x, int y, int z);

        /** The replacement must be visible to the next isStone call. */
        void place(int x, int y, int z, VeinType type);
    }

    public static void generate(Random random, Field field) {
        for (VeinType type : VeinType.values()) {
            for (int i = 0; i < type.attempts; i++) {
                if (random.nextInt(10) != 0) continue;
                int x = random.nextInt(16);
                int z = random.nextInt(16);
                int y = type.originY(random);
                if (!field.isStone(x, y, z)) continue;
                int target = type.targetSize(random, y);
                if (target > 0) grow(random, field, type, x, y, z, target);
            }
        }
    }

    /** Each child consumes part of the same budget. A blocked path leaves its remainder for the parent. */
    private static int grow(Random random, Field field, VeinType type, int x, int y, int z, int remaining) {
        field.place(x, y, z, type);
        remaining--;
        for (int i = 0; i < 16 && remaining > 0; i++) {
            int axis = random.nextInt(3);
            int step = random.nextInt(2) == 0 ? -1 : 1;
            int nx = axis == 0 ? x + step : x;
            int ny = axis == 1 ? y + step : y;
            int nz = axis == 2 ? z + step : z;
            if (ny >= 0 && ny < 256 && field.isStone(nx, ny, nz)) {
                remaining = grow(random, field, type, nx, ny, nz, remaining);
            }
        }
        return remaining;
    }
}
