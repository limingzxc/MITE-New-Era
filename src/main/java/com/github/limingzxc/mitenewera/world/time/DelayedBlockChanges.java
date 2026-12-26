package com.github.limingzxc.mitenewera.world.time;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.Set;

/** DIFF-W-131. One countdown queue per dimension, owned by the world thread. */
public final class DelayedBlockChanges<T> {

    public interface Blocks<T> {

        T read(int x, int y, int z);

        void write(int x, int y, int z, T target, int metadata, int flags);
    }

    private final T stillWater;
    private final T flowingWater;
    private final T stillLava;
    private final T flowingLava;
    private final List<Change<T>> pending = new LinkedList<>();
    private final List<Change<T>> additions = new ArrayList<>();
    private boolean stepping;

    public DelayedBlockChanges(T stillWater, T flowingWater, T stillLava, T flowingLava) {
        Set<T> fluids = new HashSet<>(Arrays.asList(stillWater, flowingWater, stillLava, flowingLava));
        if (fluids.contains(null) || fluids.size() != 4) {
            throw new IllegalArgumentException("Four distinct water and lava keys are required");
        }
        this.stillWater = stillWater;
        this.flowingWater = flowingWater;
        this.stillLava = stillLava;
        this.flowingLava = flowingLava;
    }

    public void schedule(int x, int y, int z, T original, T target, int metadata, int delay) {
        if (original == null || target == null || metadata < 0) {
            throw new IllegalArgumentException("Both block keys and a concrete target metadata value are required");
        }
        List<Change<T>> destination = stepping ? additions : pending;
        destination.add(new Change<>(x, y, z, original, target, metadata, delay));
    }

    public boolean isScheduledToBecome(int x, int y, int z, T target, int metadata) {
        for (Change<T> change : pending) {
            if (change.matches(x, y, z, target, metadata)) return true;
        }
        for (Change<T> change : additions) {
            if (change.matches(x, y, z, target, metadata)) return true;
        }
        return false;
    }

    /**
     * Run once per service step, including when age is held. Pass flush before saving.
     * Project policy: consume due entries in insertion order, defer callback additions to the next pass.
     */
    public void step(Blocks<T> blocks, boolean flush) {
        if (blocks == null) throw new IllegalArgumentException("Block access is required");
        if (stepping) throw new IllegalStateException("Cannot nest a countdown pass");
        stepping = true;
        try {
            Iterator<Change<T>> iterator = pending.iterator();
            while (iterator.hasNext()) {
                Change<T> change = iterator.next();
                if (--change.remaining > 0 && !flush) continue;
                T current = blocks.read(change.x, change.y, change.z);
                iterator.remove();
                if (accepts(change.original, current)) {
                    blocks.write(change.x, change.y, change.z, change.target, change.metadata, 3);
                }
            }
        } finally {
            stepping = false;
            if (!additions.isEmpty()) {
                pending.addAll(additions);
                additions.clear();
            }
        }
    }

    private boolean accepts(T original, T current) {
        return original.equals(current) || stillWater.equals(original) && flowingWater.equals(current)
            || flowingLava.equals(original) && stillLava.equals(current);
    }

    private static final class Change<T> {

        private final int x;
        private final int y;
        private final int z;
        private final T original;
        private final T target;
        private final int metadata;
        private long remaining;

        private Change(int x, int y, int z, T original, T target, int metadata, int delay) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.original = original;
            this.target = target;
            this.metadata = metadata;
            remaining = delay;
        }

        private boolean matches(int x, int y, int z, T target, int metadata) {
            return this.x == x && this.y == y
                && this.z == z
                && this.target.equals(target)
                && (metadata < 0 || this.metadata == metadata);
        }
    }
}
