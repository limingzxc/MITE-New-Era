package com.github.limingzxc.mitenewera.world.time;

import static com.github.limingzxc.mitenewera.world.time.ChunkCatchUpSelection.nearestSquared;
import static com.github.limingzxc.mitenewera.world.time.ChunkCatchUpSelection.select;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.time.ChunkCatchUpSelection.Chunk;

public class ChunkCatchUpSelectionTest {

    private final Chunk origin = new Chunk(0, 0);
    private final Chunk a = new Chunk(4, -1);
    private final Chunk b = new Chunk(-2, -1);
    private final Chunk c = new Chunk(-9, 4);
    private final Chunk d = new Chunk(3, 2);

    @Test
    public void lightLoadKeepsTheWholeInputOrderInAnIndependentSnapshot() {
        List<Chunk> input = new ArrayList<>(Arrays.asList(c, a, b, d));
        List<Chunk> snapshot = select(input, Math.nextDown(.5), 0);
        input.clear();
        assertEquals(Arrays.asList(c, a, b, d), snapshot);
        assertThrows(UnsupportedOperationException.class, () -> snapshot.add(origin));
        assertTrue(select(input, .5, 1).isEmpty());
    }

    @Test
    public void halfLoadUsesCallerOrderAndExplicitRemainder() {
        List<Chunk> input = Arrays.asList(c, a, b, d, origin);
        assertEquals(Arrays.asList(c, b, origin), select(input, .5, 0));
        assertEquals(Arrays.asList(a, d), select(input, .5, 1));
        assertEquals(Arrays.asList(a, b, origin), select(Arrays.asList(a, c, b, d, origin), .5, 0));
        assertTrue(select(input, 1, 6).isEmpty());
    }

    @Test
    public void everyActiveChunkAppearsOnceAcrossTheRemaindersOfOneStableSnapshot() {
        List<Chunk> active = new ArrayList<>();
        for (int i = -16; i <= 16; i++) active.add(new Chunk(i, -i * 31));
        Set<Chunk> seen = new HashSet<>();
        for (int r = 0; r < 7; r++) {
            for (Chunk chunk : select(active, 1, r)) {
                assertTrue(seen.add(chunk));
                assertEquals(r, (chunk.getX() + 16) % 7);
                assertEquals(-chunk.getX() * 31, chunk.getZ());
            }
        }
        assertEquals(new HashSet<>(active), seen);
    }

    @Test
    public void nearestPlayerDeterminesTheBudgetIndependentlyOfInputOrderAndRepeatedLocations() {
        long distance = nearestSquared(origin, Arrays.asList(c, b, b, a)).getAsLong();
        assertEquals(5, distance);
        assertEquals(distance, nearestSquared(origin, Arrays.asList(a, b, c)).getAsLong());
        assertEquals(0, nearestSquared(b, Arrays.asList(a, b, c)).getAsLong());
        ChunkCatchUpRules.Plan plan = ChunkCatchUpRules
            .plan(ChunkCatchUpRules.World.OTHER_DIMENSION, ChunkCatchUpRules.Forwarding.ENABLED, 1, 10001, distance);
        assertEquals(4000, plan.getTicks());
    }

    @Test
    public void noPlayersLeaveTheDistanceUnresolved() {
        assertFalse(nearestSquared(origin, Collections.emptyList()).isPresent());
    }

    @Test
    public void extremeChunkCoordinatesCannotWrapIntoTheNearestBudget() {
        int min = Integer.MIN_VALUE;
        int max = Integer.MAX_VALUE;
        Chunk corner = new Chunk(min, min);
        Chunk opposite = new Chunk(max, max);
        assertEquals(Long.MAX_VALUE, nearestSquared(corner, Arrays.asList(opposite)).getAsLong());
        assertEquals(Long.MAX_VALUE, nearestSquared(origin, Arrays.asList(corner)).getAsLong());
        assertEquals(2, nearestSquared(corner, Arrays.asList(opposite, new Chunk(min + 1, min + 1))).getAsLong());
        assertEquals(1, nearestSquared(opposite, Arrays.asList(new Chunk(max, max - 1), corner)).getAsLong());
    }

    @Test
    public void twoAxisDistancesMatchExactArithmeticUpToAndAcrossTheLongLimit() {
        int[] values = { Integer.MIN_VALUE, -1, 0, 1, 889516851, 889516852, Integer.MAX_VALUE };
        for (int x : values) {
            for (int z : values) {
                Chunk target = new Chunk(Integer.MIN_VALUE, 0);
                BigInteger dx = BigInteger.valueOf((long) x - Integer.MIN_VALUE);
                BigInteger dz = BigInteger.valueOf(z);
                BigInteger exact = dx.pow(2)
                    .add(dz.pow(2));
                long expected = exact.min(BigInteger.valueOf(Long.MAX_VALUE))
                    .longValueExact();
                assertEquals(expected, nearestSquared(target, Arrays.asList(new Chunk(x, z))).getAsLong());
            }
        }
    }

    @Test
    public void rejectsInvalidRemaindersDuplicateActivePositionsAndMissingInputs() {
        List<Chunk> input = Arrays.asList(origin, b);
        assertThrows(IllegalArgumentException.class, () -> select(input, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> select(input, .5, -1));
        assertThrows(IllegalArgumentException.class, () -> select(input, .5, 2));
        assertThrows(IllegalArgumentException.class, () -> select(input, Double.NaN, 0));
        assertThrows(IllegalArgumentException.class, () -> select(Arrays.asList(b, new Chunk(-2, -1)), .5, 0));
        assertThrows(IllegalArgumentException.class, () -> select(Arrays.asList(a, null), .5, 0));
        assertThrows(IllegalArgumentException.class, () -> select(null, .5, 0));
        assertThrows(IllegalArgumentException.class, () -> nearestSquared(null, input));
        assertThrows(IllegalArgumentException.class, () -> nearestSquared(origin, null));
        assertThrows(IllegalArgumentException.class, () -> nearestSquared(origin, Arrays.asList(origin, null)));
    }
}
