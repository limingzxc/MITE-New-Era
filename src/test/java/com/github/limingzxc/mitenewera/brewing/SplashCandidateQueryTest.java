package com.github.limingzxc.mitenewera.brewing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import com.github.limingzxc.mitenewera.brewing.SplashCandidateQuery.Box;

/** G02-19 / ADV-007. The caller supplies a server-side collision and a recordable living query. */
public class SplashCandidateQueryTest {

    private static final Box BOTTLE = new Box(10.25, 63, -8.5, 10.75, 64.5, -8);

    @Test
    public void queriesLivingOnceWithAllSixExpandedFaces() {
        List<Box> queries = new ArrayList<>();
        SplashCandidateQuery.collect(BOTTLE, box -> {
            queries.add(box);
            return Collections.singletonList(0.0);
        }, Double::doubleValue);

        assertEquals(1, queries.size());
        Box box = queries.get(0);
        assertEquals(6.25, box.minX, 0.0);
        assertEquals(61, box.minY, 0.0);
        assertEquals(-12.5, box.minZ, 0.0);
        assertEquals(14.75, box.maxX, 0.0);
        assertEquals(66.5, box.maxY, 0.0);
        assertEquals(-4, box.maxZ, 0.0);
    }

    @Test
    public void filtersOnlyTheReturnedLivingObjects() {
        Object center = new Object();
        Object outside = new Object();
        Object near = new Object();
        List<Object> living = Arrays.asList(center, outside, near);
        List<Object> measured = new ArrayList<>();

        List<Object> candidates = SplashCandidateQuery.collect(BOTTLE, box -> living, target -> {
            measured.add(target);
            if (target == center) {
                return 0.0;
            }
            return target == near ? 9.0 : 25.0;
        });

        assertEquals(3, measured.size());
        assertTrue(measured.containsAll(living));
        assertEquals(2, candidates.size());
        assertTrue(candidates.contains(center));
        assertTrue(candidates.contains(near));
    }

    @Test
    public void usesAStrictSquaredDistanceLimit() {
        double inside = Math.nextDown(16.0);
        assertEquals(Collections.singletonList(inside), collectAt(16.0, inside, Math.nextUp(16.0)));
    }

    @Test
    public void returnsEmptyWhenAllAreOutside() {
        assertTrue(collectAt(16.0, 32.0).isEmpty());
    }

    @Test
    public void emptyQueryNeedsNoDistances() {
        List<Object> candidates = SplashCandidateQuery.collect(
            BOTTLE,
            box -> Collections.emptyList(),
            target -> { throw new AssertionError("An empty query has no target to measure"); });
        assertTrue(candidates.isEmpty());
    }

    @Test
    public void rejectsInvalidSquaredDistances() {
        for (double squared : new double[] { -1.0, Double.NaN, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY }) {
            assertThrows(IllegalArgumentException.class, () -> collectAt(squared));
        }
    }

    private static List<Double> collectAt(Double... squaredDistances) {
        return SplashCandidateQuery.collect(BOTTLE, box -> Arrays.asList(squaredDistances), Double::doubleValue);
    }
}
