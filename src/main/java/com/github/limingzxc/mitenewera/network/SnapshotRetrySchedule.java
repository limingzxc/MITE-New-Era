package com.github.limingzxc.mitenewera.network;

/** Game-thread retry timing for a newly created or transferred local player. */
public final class SnapshotRetrySchedule {

    private static final int INTERVAL_TICKS = 20;
    private boolean pending;
    private int ticksUntilRequest;

    public void restart() {
        pending = true;
        ticksUntilRequest = 0;
    }

    public void stop() {
        pending = false;
    }

    /** First request is immediate; subsequent requests are exactly 20 ticks apart. */
    public boolean shouldRequestThisTick() {
        if (!pending || --ticksUntilRequest > 0) return false;
        ticksUntilRequest = INTERVAL_TICKS;
        return true;
    }
}
