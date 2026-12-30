package com.github.limingzxc.mitenewera.world.spawn;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** WORLD-013 changes to a supplied hostile spawn list. */
public final class UnderworldSpawnRules {

    private static final List<String> REMOVED = Arrays.asList("Skeleton", "Zombie", "Ghoul", "Revenant", "BoneLord");

    private UnderworldSpawnRules() {}

    /** Read-only snapshot keeping all surviving rows in order, followed by one row per addition. */
    public static List<Entry> fromBase(List<Entry> base) {
        Objects.requireNonNull(base, "base");
        List<Entry> result = new ArrayList<>();
        for (Entry entry : base) {
            Objects.requireNonNull(entry, "base entry");
            if (!REMOVED.contains(entry.id)) {
                result.add(entry);
            }
        }
        result.add(new Entry("CaveSpider", 40, 1, 2));
        result.add(new Entry("Longdead", 40, 1, 2));
        result.add(new Entry("AncientBoneLord", 5, 1, 1));
        return Collections.unmodifiableList(result);
    }

    public static final class Entry {

        public final String id;
        public final int weight;
        public final int minGroupSize;
        public final int maxGroupSize;

        public Entry(String id, int weight, int minGroupSize, int maxGroupSize) {
            this.id = Objects.requireNonNull(id, "id");
            this.weight = weight;
            this.minGroupSize = minGroupSize;
            this.maxGroupSize = maxGroupSize;
        }
    }
}
