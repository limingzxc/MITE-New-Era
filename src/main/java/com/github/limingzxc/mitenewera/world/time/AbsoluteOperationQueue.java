package com.github.limingzxc.mitenewera.world.time;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.function.BiPredicate;

/** DIFF-W-128/131. One dimension, serviced by its world thread even when the age stays fixed. */
public final class AbsoluteOperationQueue<T> {

    /** The duplicate policy only sees the type, position and absolute tick, in existing/candidate order. */
    public static final class Key {

        public final String type;
        public final int x;
        public final int y;
        public final int z;
        public final long tick;

        public Key(String type, int x, int y, int z, long tick) {
            if (type == null || type.isEmpty()) throw new IllegalArgumentException("Operation type is required");
            this.type = type;
            this.x = x;
            this.y = y;
            this.z = z;
            this.tick = tick;
        }
    }

    public static final class Operation<T> {

        public final Key key;
        public final T payload;
        public final boolean flushOnExit;

        public Operation(Key key, T payload, boolean flushOnExit) {
            if (key == null) throw new IllegalArgumentException("An absolute operation key is required");
            this.key = key;
            this.payload = payload;
            this.flushOnExit = flushOnExit;
        }
    }

    private final List<Operation<T>> pending = new LinkedList<>();
    private final BiPredicate<Key, Key> isDuplicate;

    public AbsoluteOperationQueue(BiPredicate<Key, Key> isDuplicate) {
        if (isDuplicate == null) throw new IllegalArgumentException("A duplicate policy is required");
        this.isDuplicate = isDuplicate;
    }

    public boolean schedule(Operation<T> operation, boolean allowDuplicates) {
        if (operation == null) throw new IllegalArgumentException("Operation is required");
        if (!allowDuplicates) {
            for (Operation<T> existing : pending) {
                if (isDuplicate.test(existing.key, operation.key)) return false;
            }
        }
        pending.add(operation);
        return true;
    }

    public int size() {
        return pending.size();
    }

    /** W-A04/05. Call once per service step, including steps that repeat the same world age. */
    public List<Operation<T>> takeCurrent(long age) {
        return drain(age, false);
    }

    /** Exit flush leaves both expired entries and entries without an exit flag in the queue. */
    public List<Operation<T>> flushOnExit(long age) {
        return drain(age, true);
    }

    // Project policy: hand off a detached batch in insertion order. The caller owns execution and error handling.
    private List<Operation<T>> drain(long age, boolean exiting) {
        if (age < 0) throw new IllegalArgumentException("World age must be nonnegative");
        List<Operation<T>> selected = new ArrayList<>();
        Iterator<Operation<T>> iterator = pending.iterator();
        while (iterator.hasNext()) {
            Operation<T> operation = iterator.next();
            long tick = operation.key.tick;
            if (exiting) {
                if (!operation.flushOnExit || tick < age) continue;
            } else if (tick > age) {
                continue;
            }
            iterator.remove();
            if (exiting || tick == age) selected.add(operation);
        }
        return Collections.unmodifiableList(selected);
    }
}
