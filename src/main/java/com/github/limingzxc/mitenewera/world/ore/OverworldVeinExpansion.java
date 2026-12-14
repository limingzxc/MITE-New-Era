package com.github.limingzxc.mitenewera.world.ore;

import java.util.Objects;

/** WORLD-017. Expand one supplied Overworld start in an isolated grid. */
public final class OverworldVeinExpansion {

    private static final int ATTEMPTS_PER_BLOCK = 16;

    private OverworldVeinExpansion() {}

    public enum Axis {
        X,
        Y,
        Z
    }

    /** Supply the choices directly. No mapping from random draws is assumed. */
    public interface Directions {

        Axis nextAxis();

        boolean nextPositive();
    }

    /** Record a placement only on a replaceable cell. A placed cell is no longer replaceable. */
    @FunctionalInterface
    public interface Grid {

        boolean tryPlace(int x, int y, int z);
    }

    /** The caller supplies a valid start and the final target. Return the actual number placed. */
    public static int grow(OverworldOreStart start, int targetBlocks, Grid grid, Directions directions) {
        if (targetBlocks <= 0) throw new IllegalArgumentException("Target must be positive");
        return grow(start.x, start.y, start.z, targetBlocks, grid, directions);
    }

    private static int grow(int x, int y, int z, int remaining, Grid grid, Directions directions) {
        if (!grid.tryPlace(x, y, z)) return 0;
        int placed = 1;
        for (int i = 0; i < ATTEMPTS_PER_BLOCK && placed < remaining; i++) {
            Axis axis = Objects.requireNonNull(directions.nextAxis(), "axis");
            int step = directions.nextPositive() ? 1 : -1;
            int nextX = axis == Axis.X ? x + step : x;
            int nextY = axis == Axis.Y ? y + step : y;
            int nextZ = axis == Axis.Z ? z + step : z;
            placed += grow(nextX, nextY, nextZ, remaining - placed, grid, directions);
        }
        return placed;
    }
}
