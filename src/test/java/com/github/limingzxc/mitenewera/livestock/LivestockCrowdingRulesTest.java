package com.github.limingzxc.mitenewera.livestock;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class LivestockCrowdingRulesTest {

    @Test
    public void indoorsSkipsTheQuery() {
        RecordingQuery query = new RecordingQuery(0);

        assertTrue(LivestockCrowdingRules.isCrowded(false, query));
        assertEquals(0, query.calls);
    }

    @Test
    public void twoLivingEntitiesOutdoorsAreNotCrowded() {
        assertOutdoorCrowding(2, false);
    }

    @Test
    public void threeLivingEntitiesOutdoorsAreCrowded() {
        assertOutdoorCrowding(3, true);
    }

    @Test
    public void outdoorCountsOnEitherSideOfTheBoundary() {
        assertOutdoorCrowding(0, false);
        assertOutdoorCrowding(4, true);
    }

    private static void assertOutdoorCrowding(int count, boolean expected) {
        RecordingQuery query = new RecordingQuery(count);

        assertEquals(expected, LivestockCrowdingRules.isCrowded(true, query));
        assertEquals(1, query.calls);
        assertArrayEquals(new double[] { 2, .5, 2 }, query.expansion, 0);
    }

    private static final class RecordingQuery implements LivestockCrowdingRules.EntityLivingQuery {

        private final int count;
        private int calls;
        private double[] expansion;

        private RecordingQuery(int count) {
            this.count = count;
        }

        @Override
        public int countInExpandedOwnBox(double x, double y, double z) {
            calls++;
            expansion = new double[] { x, y, z };
            return count;
        }
    }
}
