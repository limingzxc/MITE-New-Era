package com.github.limingzxc.mitenewera.network;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SnapshotRetryScheduleTest {

    @Test
    public void firstRequestIsImmediateAndRetriesAreExactlyTwentyTicksApart() {
        SnapshotRetrySchedule schedule = new SnapshotRetrySchedule();
        assertFalse(schedule.shouldRequestThisTick());
        schedule.restart();
        assertTrue(schedule.shouldRequestThisTick());
        for (int interval = 0; interval < 3; interval++) {
            for (int tick = 1; tick < 20; tick++) {
                assertFalse("Must not retry before tick 20: " + tick, schedule.shouldRequestThisTick());
            }
            assertTrue("Retry must happen at tick 20", schedule.shouldRequestThisTick());
        }
    }

    @Test
    public void validSnapshotOrDisconnectStopsRetriesUntilTheNextPlayerLifecycle() {
        SnapshotRetrySchedule schedule = new SnapshotRetrySchedule();
        schedule.restart();
        assertTrue(schedule.shouldRequestThisTick());
        schedule.stop();
        for (int tick = 0; tick < 40; tick++) assertFalse(schedule.shouldRequestThisTick());
        schedule.restart();
        assertTrue(schedule.shouldRequestThisTick());
    }
}
