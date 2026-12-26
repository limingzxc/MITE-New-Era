package com.github.limingzxc.mitenewera.world.time;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.OptionalLong;
import java.util.Set;

/** DIFF-W-130. Select one partition of an ordered active set and measure distance in chunk coordinates. */
public final class ChunkCatchUpSelection {

    private ChunkCatchUpSelection() {}

    public static final class Chunk {

        private final int x;
        private final int z;

        public Chunk(int x, int z) {
            this.x = x;
            this.z = z;
        }

        public int getX() {
            return x;
        }

        public int getZ() {
            return z;
        }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof Chunk)) return false;
            Chunk chunk = (Chunk) other;
            return x == chunk.x && z == chunk.z;
        }

        @Override
        public int hashCode() {
            return 31 * x + z;
        }
    }

    /**
     * Project policy uses zero-based positions in the caller's stable iteration order.
     * The caller chooses the remainder. For a single partition it must be zero.
     */
    public static List<Chunk> select(List<Chunk> active, double serverLoad, int remainder) {
        int partitions = ChunkCatchUpRules.partitions(serverLoad);
        if (active == null || remainder < 0 || remainder >= partitions) {
            throw new IllegalArgumentException("An active snapshot and a valid partition remainder are required");
        }
        Set<Chunk> seen = new HashSet<>();
        List<Chunk> selected = new ArrayList<>();
        int index = 0;
        for (Chunk chunk : active) {
            if (chunk == null || !seen.add(chunk)) {
                throw new IllegalArgumentException("The active set requires unique, non-null chunk coordinates");
            }
            if (index % partitions == remainder) selected.add(chunk);
            index++;
        }
        return Collections.unmodifiableList(selected);
    }

    /**
     * The caller supplies eligible player chunks in the same dimension. Empty means no distance is known.
     * Saturating above Long.MAX_VALUE preserves every distance bracket used for catch-up.
     */
    public static OptionalLong nearestSquared(Chunk target, List<Chunk> players) {
        if (target == null || players == null) {
            throw new IllegalArgumentException("Target and player positions are required");
        }
        if (players.isEmpty()) return OptionalLong.empty();
        long nearest = Long.MAX_VALUE;
        for (Chunk player : players) {
            if (player == null) throw new IllegalArgumentException("Missing player position");
            long dx = (long) target.x - player.x;
            long dz = (long) target.z - player.z;
            // Each coordinate delta fits in 33 signed bits. Only square it if the result fits in a long.
            if (Math.abs(dx) > 3037000499L || Math.abs(dz) > 3037000499L) continue;
            long xSquared = dx * dx;
            long zSquared = dz * dz;
            if (xSquared <= Long.MAX_VALUE - zSquared) nearest = Math.min(nearest, xSquared + zSquared);
        }
        return OptionalLong.of(nearest);
    }
}
