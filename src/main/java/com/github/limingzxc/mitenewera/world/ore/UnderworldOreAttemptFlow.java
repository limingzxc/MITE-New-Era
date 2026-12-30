package com.github.limingzxc.mitenewera.world.ore;

import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Random;

/**
 * G04-13 / WORLD-014 and WORLD-016. Resolves one underground budget attempt through its starting
 * column and starting Y. The caller owns any surrounding budget loop and world mutation.
 */
public final class UnderworldOreAttemptFlow {

    private UnderworldOreAttemptFlow() {}

    /** WORLD-014 leaves the column random API to the caller, so the flow only fixes its position. */
    @FunctionalInterface
    public interface ColumnPicker {

        Column select(Random random);
    }

    /** A chunk column selected before height sampling. Its coordinate bounds belong to the caller. */
    public static final class Column {

        private final int x;
        private final int z;

        public Column(int x, int z) {
            this.x = x;
            this.z = z;
        }

        public int getX() {
            return x;
        }

        public int getZ() {
            return z;
        }
    }

    /** Immutable output for the one attempt that reached a starting point. */
    public static final class Attempt {

        private final OreAttemptRules.Resource resource;
        private final UnderworldOreHeight.Kind kind;
        private final int offset;
        private final int attemptIndex;
        private final int budget;
        private final Column column;
        private final int y;

        private Attempt(OreAttemptRules.Resource resource, UnderworldOreHeight.Kind kind, int offset, int attemptIndex,
            int budget, Column column, int y) {
            this.resource = resource;
            this.kind = kind;
            this.offset = offset;
            this.attemptIndex = attemptIndex;
            this.budget = budget;
            this.column = column;
            this.y = y;
        }

        public OreAttemptRules.Resource getResource() {
            return resource;
        }

        public UnderworldOreHeight.Kind getKind() {
            return kind;
        }

        public int getOffset() {
            return offset;
        }

        public int getAttemptIndex() {
            return attemptIndex;
        }

        public int getBudget() {
            return budget;
        }

        public Column getColumn() {
            return column;
        }

        public int getY() {
            return y;
        }
    }

    /**
     * Resolves exactly one attempt in the supplied underground budget. Missing or exhausted budget
     * returns empty without consuming randomness. A gate miss also returns empty without selecting a
     * column or height. A hit selects the column first, then delegates the unchanged offset to the
     * existing underground height rule.
     */
    public static Optional<Attempt> tryOnce(OreAttemptRules.Resource resource, UnderworldOreHeight.Kind kind,
        int offset, int attemptIndex, Random random, ColumnPicker columnPicker) {
        if (resource == null || kind == null || random == null || columnPicker == null) {
            throw new IllegalArgumentException("Resource, kind, random and column picker are required");
        }
        if (attemptIndex < 0) throw new IllegalArgumentException("Attempt index must be nonnegative");
        UnderworldOreHeight.validateOffset(offset);

        OptionalInt budget = resource.underworldBudget(offset);
        if (!budget.isPresent() || attemptIndex >= budget.getAsInt()) return Optional.empty();
        if (!OreAttemptRules.passesGate(random)) return Optional.empty();

        Column column = Objects.requireNonNull(columnPicker.select(random), "Column picker returned null");
        int y = UnderworldOreHeight.sampleY(kind, offset, random::nextInt);
        return Optional.of(new Attempt(resource, kind, offset, attemptIndex, budget.getAsInt(), column, y));
    }
}
