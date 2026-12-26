package com.github.limingzxc.mitenewera.world.sleep;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.IntPredicate;

import org.junit.Test;

public class SleepPathTest {

    private static final IntPredicate NO_LOOKUP = index -> {
        fail("Must reject the endpoint before testing visibility");
        return false;
    };

    @Test
    public void emptyOrPartialPathOutsideTheSphereCannotWakeAnyone() {
        assertEquals(-1, SleepPath.arrival(0, 0, 0, 0, NO_LOOKUP));
        assertEquals(-1, SleepPath.arrival(6, 1, -1, 1, NO_LOOKUP));
        assertEquals(-1, SleepPath.arrival(6, -2, 0, 0, NO_LOOKUP));
        assertEquals(-1, SleepPath.arrival(6, 0, 0, 4294967295L, NO_LOOKUP));
    }

    @Test
    public void diagonalEndpointWithinTwoChoosesTheFirstVisibleNodeOfTheLastEight() {
        List<Integer> visited = new ArrayList<>();
        int index = SleepPath.arrival(12, -1, 1, 0, i -> {
            visited.add(i);
            return i < 4 || i >= 6;
        });
        assertEquals(6, index);
        assertEquals(Arrays.asList(4, 5, 6), visited);
    }

    @Test
    public void obstructedPathsFallBackToTheBeginningOfTheirOwnWindow() {
        for (int length : new int[] { 1, 7, 8, 9, 25 }) {
            List<Integer> visited = new ArrayList<>();
            int index = SleepPath.arrival(length, 0, 0, 0, i -> {
                visited.add(i);
                return false;
            });
            assertEquals(Math.max(0, length - 8), index);
            assertEquals(Math.min(length, 8), visited.size());
            assertEquals(Integer.valueOf(length - 1), visited.get(visited.size() - 1));
        }
    }

    @Test
    public void malformedPathsAreNotSuccessfulSearches() {
        assertThrows(IllegalArgumentException.class, () -> SleepPath.arrival(-1, 0, 0, 0, NO_LOOKUP));
        assertThrows(IllegalArgumentException.class, () -> SleepPath.arrival(1, 0, 0, 0, null));
    }
}
