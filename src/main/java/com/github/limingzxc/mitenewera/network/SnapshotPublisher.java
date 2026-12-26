package com.github.limingzxc.mitenewera.network;

/** One server-thread stream per live connection, including same-ID respawns. */
final class SnapshotPublisher {

    private long generation;
    private long sequence;
    private long lastRequestTick;

    boolean request(long requested, long tick) {
        if (requested <= 0 || requested < generation) return false;
        if (generation != 0 && tick >= lastRequestTick && tick - lastRequestTick < 20L) return false;
        lastRequestTick = tick;
        generation = requested;
        return true;
    }

    long generation() {
        return generation;
    }

    long nextSequence() {
        return ++sequence;
    }
}
