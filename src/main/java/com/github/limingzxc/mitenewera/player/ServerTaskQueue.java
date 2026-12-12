package com.github.limingzxc.mitenewera.player;

import java.util.Objects;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.function.Consumer;

/** Bounded handoff from network callbacks to the server thread. */
public final class ServerTaskQueue {

    private final ArrayBlockingQueue<Runnable> tasks;

    public ServerTaskQueue(int capacity) {
        tasks = new ArrayBlockingQueue<Runnable>(capacity);
    }

    /** False means the request was rejected; callers must not pretend it was queued. */
    public boolean offer(Runnable task) {
        return tasks.offer(Objects.requireNonNull(task, "task"));
    }

    /** Work added while draining cannot make one tick run without a bound. */
    public int drain(int limit, Consumer<RuntimeException> failureHandler) {
        if (limit <= 0) throw new IllegalArgumentException("limit must be positive");
        Objects.requireNonNull(failureHandler, "failureHandler");
        int executed = 0;
        Runnable task;
        while (executed < limit && (task = tasks.poll()) != null) {
            executed++;
            try {
                task.run();
            } catch (RuntimeException failure) {
                failureHandler.accept(failure);
            }
        }
        return executed;
    }

    public void clear() {
        tasks.clear();
    }
}
