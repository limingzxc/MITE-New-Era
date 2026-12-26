package com.github.limingzxc.mitenewera.world.farm;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** FARM-002. The caller supplies the field, any write operation and container handling. */
public final class SoilCareRules {

    private SoilCareRules() {}

    /** Relative to the selected soil block. Return -1 for non-farmland, otherwise its full metadata. */
    @FunctionalInterface
    public interface Field {

        int farmlandMetadata(int dx, int dy, int dz);
    }

    public enum WaterSource {
        NONE,
        BOWL,
        BOTTLE,
        BUCKET
    }

    public enum Outcome {
        WATERED,
        EVAPORATED,
        NO_MOISTURE_CHANGE,
        FERTILIZED,
        ALREADY_FERTILIZED,
        INVALID_SOIL,
        NO_USABLE_WATER
    }

    public static final class Change {

        public final int dx;
        public final int dy;
        public final int dz;
        public final int before;
        public final int after;

        private Change(int dx, int dz, int before, int after) {
            this.dx = dx;
            this.dy = 0;
            this.dz = dz;
            this.before = before;
            this.after = after;
        }
    }

    public static final class Plan {

        public final Outcome outcome;
        public final List<Change> changes;

        private Plan(Outcome outcome, List<Change> changes) {
            this.outcome = outcome;
            this.changes = Collections.unmodifiableList(changes);
        }

        private Plan(Outcome outcome) {
            this(outcome, Collections.emptyList());
        }
    }

    /** Evaporation is a successful interaction. Saturation alone says nothing about container consumption. */
    public static Plan water(Field field, WaterSource source, boolean nether) {
        Objects.requireNonNull(source, "source");
        if (source == WaterSource.NONE) return new Plan(Outcome.NO_USABLE_WATER);
        int center = field.farmlandMetadata(0, 0, 0);
        if (center == -1) return new Plan(Outcome.INVALID_SOIL);
        FarmlandRules.moisture(center);
        if (nether) return new Plan(Outcome.EVAPORATED);

        int radius = source == WaterSource.BUCKET ? 1 : 0;
        List<Change> changes = new ArrayList<>();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                int soil = dx == 0 && dz == 0 ? center : field.farmlandMetadata(dx, 0, dz);
                if (soil != -1 && FarmlandRules.moisture(soil) < 7) {
                    changes.add(new Change(dx, dz, soil, soil | 7));
                }
            }
        }
        return new Plan(changes.isEmpty() ? Outcome.NO_MOISTURE_CHANGE : Outcome.WATERED, changes);
    }

    @FunctionalInterface
    interface SoilWriter {

        /** A rejected write leaves the target unchanged. */
        boolean set(int dx, int dz, int metadata);
    }

    /** Apply a validated watering plan synchronously. Return false only after restoring earlier writes. */
    static boolean applyWater(Plan plan, SoilWriter writer) {
        if (plan.outcome != Outcome.WATERED && plan.outcome != Outcome.EVAPORATED) {
            throw new IllegalArgumentException("Expected a successful watering plan");
        }
        int applied = 0;
        try {
            for (Change change : plan.changes) {
                if (!writer.set(change.dx, change.dz, change.after)) break;
                applied++;
            }
            return applied == plan.changes.size();
        } finally {
            if (applied < plan.changes.size()) {
                boolean restored = true;
                for (int i = applied - 1; i >= 0; --i) {
                    Change change = plan.changes.get(i);
                    restored &= writer.set(change.dx, change.dz, change.before);
                }
                if (!restored) throw new IllegalStateException("Watering rollback failed");
            }
        }
    }

    /** The caller has already identified manure. Other treatments are outside this action. */
    public static Plan fertilizeWithManure(Field field) {
        int soil = field.farmlandMetadata(0, 0, 0);
        if (soil == -1) return new Plan(Outcome.INVALID_SOIL);
        if (FarmlandRules.fertilized(soil)) return new Plan(Outcome.ALREADY_FERTILIZED);
        return new Plan(Outcome.FERTILIZED, Collections.singletonList(new Change(0, 0, soil, soil | 8)));
    }
}
