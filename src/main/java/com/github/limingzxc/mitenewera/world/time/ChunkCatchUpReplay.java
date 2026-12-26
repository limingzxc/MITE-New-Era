package com.github.limingzxc.mitenewera.world.time;

import java.util.Random;

import com.github.limingzxc.mitenewera.world.time.ChunkCatchUpRules.Plan;

/** DIFF-W-130. Drives one selected chunk on its owning thread. The caller supplies block and weather facts. */
public final class ChunkCatchUpReplay {

    private ChunkCatchUpReplay() {}

    public interface SavedEnvironment extends AutoCloseable {

        /** Restore the live age, both pairs of rain and thunder strengths, and skylight. */
        @Override
        void close();
    }

    public interface Chunk {

        boolean isFastForwarding();

        void setFastForwarding(boolean active);

        SavedEnvironment saveEnvironment();

        /** Apply historical age, weather and skylight. Weather interpretation belongs to the adapter. */
        void useHistory(long sliceStartAge);

        void tryIceSnowOrRain();

        int sectionCount();

        boolean needsRandomTicks(int section);

        /** One candidate draw. Position sampling and eligibility of the selected block belong to the adapter. */
        void sampleBlock(int section);

        void commit(long lastAge, boolean markForSave);
    }

    /** Success advances the chunk marker once. Failure cannot roll back block or random source changes. */
    public static void run(Plan plan, Random random, Chunk chunk) {
        if (plan == null || random == null || chunk == null) {
            throw new IllegalArgumentException("A plan, random source and chunk are required");
        }
        if (chunk.isFastForwarding()) throw new IllegalStateException("Nested chunk replay");
        if (plan.getTicks() > 0) {
            try (SavedEnvironment saved = chunk.saveEnvironment()) {
                if (saved == null) throw new IllegalStateException("Missing live environment");
                chunk.setFastForwarding(true);
                for (int elapsed = 0; elapsed < plan.getTicks();) {
                    // Project convention: apply one historical sample at the start of each slice.
                    if (plan.requiresHistoricalWeather()) chunk.useHistory(plan.getStartAge() + elapsed);
                    int count = Math.min(plan.getSliceLimit(), plan.getTicks() - elapsed);
                    for (int tick = 0; tick < count; tick++) replayTick(random, chunk);
                    elapsed += count;
                }
            } finally {
                chunk.setFastForwarding(false);
            }
        }
        chunk.commit(plan.getLastAgeAfterPass(), plan.markForSave());
    }

    private static void replayTick(Random random, Chunk chunk) {
        if (random.nextInt(16) == 0) chunk.tryIceSnowOrRain();
        int sections = chunk.sectionCount();
        if (sections < 0) throw new IllegalStateException("Invalid section count");
        for (int section = 0; section < sections; section++) {
            if (!chunk.needsRandomTicks(section)) continue;
            for (int draw = 0; draw < 3; draw++) chunk.sampleBlock(section);
        }
    }
}
