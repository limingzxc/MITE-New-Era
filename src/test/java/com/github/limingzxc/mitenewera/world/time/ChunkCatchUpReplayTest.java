package com.github.limingzxc.mitenewera.world.time;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.time.AbsoluteOperationQueue.Key;
import com.github.limingzxc.mitenewera.world.time.AbsoluteOperationQueue.Operation;
import com.github.limingzxc.mitenewera.world.time.ChunkCatchUpReplay.SavedEnvironment;
import com.github.limingzxc.mitenewera.world.time.ChunkCatchUpRules.Forwarding;
import com.github.limingzxc.mitenewera.world.time.ChunkCatchUpRules.Plan;
import com.github.limingzxc.mitenewera.world.time.ChunkCatchUpRules.World;

public class ChunkCatchUpReplayTest {

    private final Rolls rolls = new Rolls();
    private final Chunk chunk = new Chunk();

    @Test
    public void wa06LimitsWorkToFourThousandBlockTicks() {
        ChunkCatchUpReplay.run(plan(10000, 3), rolls, chunk);
        assertEquals(4000, rolls.calls);
        assertEquals(250, chunk.precipitation);
        assertArrayEquals(new int[] { 12000, 0, 12000 }, chunk.samples);
        assertEquals(Arrays.asList(100L), chunk.history);
        assertEquals(4100, chunk.lastAge);
        assertTrue(chunk.save);
        assertEquals(1, chunk.commits);
        chunk.assertRestored();
    }

    @Test
    public void int09OnlyLiveAgeMayDispatchAbsoluteOperationsAfterTwoSlices() {
        AbsoluteOperationQueue<String> queue = new AbsoluteOperationQueue<>((a, b) -> false);
        Operation<String> current = operation(10100);
        queue.schedule(operation(100), true);
        queue.schedule(operation(4100), true);
        queue.schedule(current, true);
        queue.schedule(operation(10101), true);
        ChunkCatchUpReplay.run(plan(10000, 2), rolls, chunk);
        chunk.assertRestored();
        assertEquals(Arrays.asList(100L, 4100L), chunk.history);
        assertEquals(Arrays.asList(0, 4000), chunk.sliceStarts);
        assertEquals(8000, rolls.calls);
        assertEquals(8100, chunk.lastAge);
        assertEquals(4, queue.size());
        assertEquals(Arrays.asList(current), queue.takeCurrent(chunk.age));
        assertEquals(1, queue.size());
    }

    @Test
    public void finalSliceIsOnlyOneTickAndUsesHistoricalContext() {
        chunk.age = 4101;
        ChunkCatchUpReplay.run(plan(4001, 0), rolls, chunk);
        assertEquals(Arrays.asList(100L, 4100L), chunk.history);
        assertEquals(4001, rolls.calls);
        assertEquals(251, chunk.precipitation);
        assertEquals(12003, chunk.samples[0]);
        assertEquals(4101, chunk.lastAge);
        chunk.assertRestored();
    }

    @Test
    public void historyDependsOnDebtAndWorldWhileSaveThresholdPrecedesBudget() {
        for (int debt : new int[] { 599, 600, 1999, 2000 }) {
            Chunk sample = new Chunk();
            sample.age = 100 + debt;
            ChunkCatchUpReplay.run(plan(debt, 30), new Rolls(), sample);
            assertEquals(250, sample.ticks);
            assertEquals(debt >= 600, sample.save);
            assertEquals(debt >= 2000 ? 1 : 0, sample.history.size());
            sample.assertRestored();
        }
        Plan other = ChunkCatchUpRules.plan(World.OTHER_DIMENSION, Forwarding.ENABLED, 100, 10100, 0);
        ChunkCatchUpReplay.run(other, rolls, chunk);
        assertTrue(chunk.history.isEmpty());
        assertEquals(8000, rolls.calls);
        chunk.assertRestored();
    }

    @Test
    public void dedicatedOverworldSynchronizesWithoutSamplingOrEnteringReplay() {
        Plan sync = ChunkCatchUpRules.plan(World.DEDICATED_OVERWORLD, Forwarding.ENABLED, 100, 10100, 0);
        ChunkCatchUpReplay.run(sync, rolls, chunk);
        assertEquals(0, rolls.calls);
        assertEquals(0, chunk.restores);
        assertEquals(0, chunk.transitions);
        assertEquals(10100, chunk.lastAge);
        assertEquals(1, chunk.commits);
        assertFalse(chunk.save);
    }

    @Test
    public void sectionEligibilityIsResampledEvenWithoutAWeatherHit() {
        chunk.age = 103;
        chunk.dynamic = true;
        ChunkCatchUpReplay.run(plan(3, 0), rolls, chunk);
        assertEquals(3, rolls.calls);
        assertEquals(1, chunk.precipitation);
        assertArrayEquals(new int[] { 9, 6, 9 }, chunk.samples);
        chunk.assertRestored();
    }

    @Test
    public void blockFailureInsideSecondSliceRestoresEnvironmentWithoutCommitting() {
        chunk.failAt = 4001;
        assertThrows(IllegalStateException.class, () -> ChunkCatchUpReplay.run(plan(10000, 1), rolls, chunk));
        assertEquals(4001, rolls.calls);
        assertEquals(Arrays.asList(100L, 4100L), chunk.history);
        assertEquals(0, chunk.commits);
        chunk.assertRestored();
    }

    @Test
    public void cleanupFailureStillReleasesGuardAndDoesNotHideOriginalFailure() {
        chunk.failAt = 1;
        chunk.failClose = true;
        IllegalStateException failure = assertThrows(
            IllegalStateException.class,
            () -> ChunkCatchUpReplay.run(plan(10000, 3), rolls, chunk));
        assertEquals("sample", failure.getMessage());
        assertEquals("restore", failure.getSuppressed()[0].getMessage());
        assertEquals(0, chunk.commits);
        chunk.assertRestored();
    }

    @Test
    public void invalidOrReentrantWorkDoesNotDisturbExistingReplay() {
        Plan plan = plan(10000, 3);
        assertThrows(IllegalArgumentException.class, () -> ChunkCatchUpReplay.run(plan, null, chunk));
        chunk.forwarding = true;
        assertThrows(IllegalStateException.class, () -> ChunkCatchUpReplay.run(plan, rolls, chunk));
        assertTrue(chunk.forwarding);
        assertEquals(0, rolls.calls);
        assertEquals(0, chunk.transitions + chunk.commits);
    }

    private static Plan plan(int debt, int distanceSquared) {
        return ChunkCatchUpRules
            .plan(World.SINGLE_PLAYER_OVERWORLD, Forwarding.ENABLED, 100, 100 + debt, distanceSquared);
    }

    private static Operation<String> operation(long tick) {
        return new Operation<>(new Key("probe", 0, 0, 0, tick), "sample", false);
    }

    private static final class Rolls extends Random {

        private static final long serialVersionUID = 1L;
        int calls;

        @Override
        public int nextInt(int bound) {
            assertEquals(16, bound);
            return calls++ % bound;
        }
    }

    private static final class Chunk implements ChunkCatchUpReplay.Chunk {

        final List<Long> history = new ArrayList<>();
        final List<Integer> sliceStarts = new ArrayList<>();
        final int[] samples = new int[3];
        final float[] live = { .1f, .2f, .3f, .4f };
        float[] weather = live.clone();
        long age = 10100;
        long initialAge;
        long lastAge;
        int skylight = 12;
        int precipitation;
        int ticks;
        int commits;
        int restores;
        int transitions;
        int failAt;
        boolean dynamic;
        boolean forwarding;
        boolean save;
        boolean failClose;

        @Override
        public boolean isFastForwarding() {
            return forwarding;
        }

        @Override
        public void setFastForwarding(boolean active) {
            transitions++;
            forwarding = active;
        }

        @Override
        public SavedEnvironment saveEnvironment() {
            initialAge = age;
            float[] snapshot = weather.clone();
            int light = skylight;
            return () -> {
                age = initialAge;
                weather = snapshot;
                skylight = light;
                restores++;
                if (failClose) throw new IllegalStateException("restore");
            };
        }

        @Override
        public void useHistory(long sliceStartAge) {
            assertTrue(forwarding);
            history.add(sliceStartAge);
            sliceStarts.add(ticks);
            age = sliceStartAge;
            Arrays.fill(weather, .8f);
            skylight = 3;
        }

        @Override
        public void tryIceSnowOrRain() {
            assertTrue(forwarding);
            assertEquals(0, ticks % 16);
            precipitation++;
        }

        @Override
        public int sectionCount() {
            assertTrue(forwarding);
            ticks++;
            return samples.length;
        }

        @Override
        public boolean needsRandomTicks(int section) {
            return section != 1 || (dynamic && ticks > 1);
        }

        @Override
        public void sampleBlock(int section) {
            assertTrue(forwarding);
            if (ticks == failAt) throw new IllegalStateException("sample");
            samples[section]++;
        }

        @Override
        public void commit(long ageAfterPass, boolean markForSave) {
            assertFalse(forwarding);
            if (ticks > 0) assertRestored();
            commits++;
            lastAge = ageAfterPass;
            save = markForSave;
        }

        void assertRestored() {
            assertEquals(initialAge, age);
            assertArrayEquals(live, weather, 0);
            assertEquals(12, skylight);
            assertFalse(forwarding);
            assertEquals(2, transitions);
            assertEquals(1, restores);
        }
    }
}
