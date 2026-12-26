package com.github.limingzxc.mitenewera.world.time;

import static com.github.limingzxc.mitenewera.world.time.ChunkCatchUpRules.Forwarding.DISABLED;
import static com.github.limingzxc.mitenewera.world.time.ChunkCatchUpRules.Forwarding.ENABLED;
import static com.github.limingzxc.mitenewera.world.time.ChunkCatchUpRules.Forwarding.TOURNAMENT_FORBIDS;
import static com.github.limingzxc.mitenewera.world.time.ChunkCatchUpRules.World.DEDICATED_OVERWORLD;
import static com.github.limingzxc.mitenewera.world.time.ChunkCatchUpRules.World.OTHER_DIMENSION;
import static com.github.limingzxc.mitenewera.world.time.ChunkCatchUpRules.World.SINGLE_PLAYER_OVERWORLD;
import static com.github.limingzxc.mitenewera.world.time.ChunkCatchUpRules.partitions;
import static com.github.limingzxc.mitenewera.world.time.ChunkCatchUpRules.plan;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.time.ChunkCatchUpRules.Plan;

public class ChunkCatchUpRulesTest {

    @Test
    public void wa06LimitsTenThousandOwedTicksToFourThousandAtSquaredDistanceThree() {
        Plan first = plan(SINGLE_PLAYER_OVERWORLD, ENABLED, 15000, 25000, 3);
        assertEquals(15000, first.getStartAge());
        assertEquals(4000, first.getTicks());
        assertEquals(19000, first.getLastAgeAfterPass());
        assertEquals(6000, first.getRemainingDebt());
        Plan next = plan(SINGLE_PLAYER_OVERWORLD, ENABLED, first.getLastAgeAfterPass(), 25000, 2);
        assertEquals(6000, next.getTicks());
        assertEquals(25000, next.getLastAgeAfterPass());
        assertEquals(0, next.getRemainingDebt());
    }

    @Test
    public void allSquaredDistanceCutoffsAreInclusive() {
        long[] distances = { 0, 2, 3, 5, 6, 10, 11, 20, 21, 29, 30, Long.MAX_VALUE };
        int[] ticks = { 8000, 8000, 4000, 4000, 2000, 2000, 1000, 1000, 500, 500, 250, 250 };
        for (int i = 0; i < distances.length; i++) {
            Plan pass = plan(OTHER_DIMENSION, ENABLED, 1, 10001, distances[i]);
            assertEquals("distance " + distances[i], ticks[i], pass.getTicks());
            assertEquals(10000 - ticks[i], pass.getRemainingDebt());
        }
    }

    @Test
    public void capsBeforeNarrowingAndKeepsOnlyTheLatestWindow() {
        for (long age : new long[] { 768001, 768002, Long.MAX_VALUE }) {
            Plan pass = plan(OTHER_DIMENSION, ENABLED, 1, age, 0);
            assertEquals(age - 768000, pass.getStartAge());
            assertEquals(age - 760000, pass.getLastAgeAfterPass());
            assertEquals(760000, pass.getRemainingDebt());
        }
        Plan almost = plan(OTHER_DIMENSION, ENABLED, 1, 768000, 0);
        assertEquals(759999, almost.getRemainingDebt());
        Plan oneTick = plan(OTHER_DIMENSION, ENABLED, Long.MAX_VALUE - 1, Long.MAX_VALUE, 0);
        assertEquals(1, oneTick.getTicks());
        assertEquals(Long.MAX_VALUE, oneTick.getLastAgeAfterPass());
    }

    @Test
    public void skipsAndSynchronizesForNewCurrentFutureOrDisabledChunks() {
        synchronizedAtNow(plan(SINGLE_PLAYER_OVERWORLD, ENABLED, 0, 9000, 2));
        synchronizedAtNow(plan(OTHER_DIMENSION, ENABLED, 9000, 9000, 2));
        synchronizedAtNow(plan(OTHER_DIMENSION, ENABLED, 9001, 9000, 2));
        synchronizedAtNow(plan(SINGLE_PLAYER_OVERWORLD, DISABLED, 1, 9000, 2));
        synchronizedAtNow(plan(OTHER_DIMENSION, TOURNAMENT_FORBIDS, 1, 9000, 2));
        synchronizedAtNow(plan(DEDICATED_OVERWORLD, ENABLED, 1, 9000, 2));
    }

    @Test
    public void saveThresholdUsesOriginalDebtEvenAtTheFarthestDistance() {
        Plan below = plan(OTHER_DIMENSION, ENABLED, 1, 600, 30);
        Plan equal = plan(OTHER_DIMENSION, ENABLED, 1, 601, 30);
        assertEquals(250, below.getTicks());
        assertEquals(250, equal.getTicks());
        assertFalse(below.markForSave());
        assertTrue(equal.markForSave());
    }

    @Test
    public void historicalSlicesDependOnOverworldDebtBeforeDistanceLimits() {
        Plan below = plan(SINGLE_PLAYER_OVERWORLD, ENABLED, 1, 2000, 0);
        Plan equal = plan(SINGLE_PLAYER_OVERWORLD, ENABLED, 1, 2001, 30);
        Plan close = plan(SINGLE_PLAYER_OVERWORLD, ENABLED, 1, 9001, 0);
        Plan other = plan(OTHER_DIMENSION, ENABLED, 1, 9001, 0);
        assertFalse(below.requiresHistoricalWeather());
        assertTrue(equal.requiresHistoricalWeather());
        assertEquals(250, equal.getSliceLimit());
        assertTrue(close.requiresHistoricalWeather());
        assertEquals(8000, close.getTicks());
        assertEquals(4000, close.getSliceLimit());
        assertFalse(other.requiresHistoricalWeather());
        assertEquals(8000, other.getSliceLimit());
    }

    @Test
    public void partitionCountSwitchesAtHalfLoadAndTruncates() {
        assertEquals(1, partitions(0));
        assertEquals(1, partitions(Math.nextDown(.5)));
        assertEquals(2, partitions(.5));
        assertEquals(3, partitions(.68));
        assertEquals(7, partitions(1));
    }

    @Test
    public void rejectsMissingPolicyOrInvalidClocksDistanceAndLoad() {
        assertThrows(IllegalArgumentException.class, () -> plan(null, ENABLED, 1, 2, 0));
        assertThrows(IllegalArgumentException.class, () -> plan(OTHER_DIMENSION, null, 1, 2, 0));
        assertThrows(IllegalArgumentException.class, () -> plan(OTHER_DIMENSION, ENABLED, -1, 2, 0));
        assertThrows(IllegalArgumentException.class, () -> plan(OTHER_DIMENSION, ENABLED, 0, -1, 0));
        assertThrows(IllegalArgumentException.class, () -> plan(OTHER_DIMENSION, ENABLED, 1, 2, -1));
        assertThrows(IllegalArgumentException.class, () -> partitions(-.01));
        assertThrows(IllegalArgumentException.class, () -> partitions(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> partitions(Double.POSITIVE_INFINITY));
    }

    private static void synchronizedAtNow(Plan pass) {
        assertEquals(9000, pass.getLastAgeAfterPass());
        assertEquals(0, pass.getTicks());
        assertEquals(0, pass.getSliceLimit());
        assertEquals(0, pass.getRemainingDebt());
        assertFalse(pass.markForSave());
        assertFalse(pass.requiresHistoricalWeather());
    }
}
