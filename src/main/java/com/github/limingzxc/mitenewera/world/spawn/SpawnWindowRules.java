package com.github.limingzxc.mitenewera.world.spawn;

import java.util.HashMap;
import java.util.Map;

/** WORLD-007. Per-player density gate and union of chunk windows for one spawning pass. */
public final class SpawnWindowRules {

    public static final int HORIZONTAL_EXPANSION = 32;
    public static final int VERTICAL_EXPANSION = 8;
    private static final int RADIUS = 8;

    private SpawnWindowRules() {}

    public static int densityLimit(boolean overworld, int footY, boolean bloodMoonNight, boolean fullMoonNight,
        float strongholdProximity) {
        if (!Float.isFinite(strongholdProximity) || strongholdProximity < 0f) {
            throw new IllegalArgumentException("Invalid stronghold proximity");
        }
        int limit = 8;
        if (overworld) {
            int minimum = bloodMoonNight ? 12 : fullMoonNight ? 10 : 8;
            int depthLimit = (int) (8 * (1 + (64L - footY) / 32f));
            limit = Math.max(depthLimit, minimum);
        }
        return (int) (limit + limit * strongholdProximity);
    }

    /** The caller counts IMob instances in the expanded player bounding box. */
    public static boolean eligible(boolean ghost, boolean excludedCompetitor, boolean dead, float health,
        int nearbyHostiles, int limit) {
        if (nearbyHostiles < 0 || limit < 0) throw new IllegalArgumentException("Invalid local population or limit");
        return !ghost && !excludedCompetitor && !dead && health > 0f && nearbyHostiles <= limit;
    }

    /** One entry per chunk, with true for an interior candidate and false for a border-only chunk. */
    public static final class Window {

        private final Map<Long, Boolean> chunks = new HashMap<>();

        /** Include one eligible player's position, in block coordinates. */
        public void include(double blockX, double blockZ) {
            int centerX = chunk(blockX);
            int centerZ = chunk(blockZ);
            for (int dx = -RADIUS; dx <= RADIUS; dx++) {
                for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                    long key = key(centerX + dx, centerZ + dz);
                    boolean interior = Math.abs(dx) < RADIUS && Math.abs(dz) < RADIUS;
                    if (interior) chunks.put(key, true);
                    else chunks.putIfAbsent(key, false);
                }
            }
        }

        public int size() {
            return chunks.size();
        }

        public int candidateCount() {
            int count = 0;
            for (boolean interior : chunks.values()) {
                if (interior) count++;
            }
            return count;
        }

        public boolean contains(int chunkX, int chunkZ) {
            return chunks.containsKey(key(chunkX, chunkZ));
        }

        public boolean isCandidate(int chunkX, int chunkZ) {
            return Boolean.TRUE.equals(chunks.get(key(chunkX, chunkZ)));
        }

        private static int chunk(double block) {
            double center = Math.floor(Math.floor(block) / 16.0);
            if (!Double.isFinite(center) || center < Integer.MIN_VALUE + RADIUS
                || center > Integer.MAX_VALUE - RADIUS) {
                throw new IllegalArgumentException("Chunk window exceeds coordinate range");
            }
            return (int) center;
        }

        private static long key(int x, int z) {
            return ((long) x << 32) | (z & 0xffffffffL);
        }
    }
}
