package com.github.limingzxc.mitenewera.network;

/** Client-thread ordering. Entity equality alone cannot distinguish two lives sharing an ID. */
public final class SnapshotReceiver {

    private final SnapshotRetrySchedule retry = new SnapshotRetrySchedule();
    private Object connection;
    private Object player;
    private int dimension;
    private int entityId;
    private long generation;
    private long lastSequence;

    public void disconnect() {
        connection = null;
        player = null;
        retry.stop();
    }

    /** A new player or connection needs a fresh echo before it can consume pushes. */
    public SnapshotRequest tick(Object handler, Object local, int id, int dim) {
        if (handler == null || local == null) {
            disconnect();
            return null;
        }
        if (handler != connection || local != player || entityId != id || dimension != dim) {
            connection = handler;
            player = local;
            entityId = id;
            dimension = dim;
            generation++;
            lastSequence = 0;
            retry.restart();
        }
        return retry.shouldRequestThisTick() ? new SnapshotRequest(generation) : null;
    }

    /** Recheck references at execution time, even before the next END tick. */
    public boolean apply(Object handler, Object local, int id, int dim, PlayerStateSyncMessage message,
        Runnable commit) {
        if (player == null || handler != connection
            || local != player
            || id != entityId
            || dim != dimension
            || !message.targets(id, dim)
            || message.generation() != generation
            || message.sequence() <= lastSequence) {
            return false;
        }
        commit.run();
        lastSequence = message.sequence();
        retry.stop();
        return true;
    }
}
