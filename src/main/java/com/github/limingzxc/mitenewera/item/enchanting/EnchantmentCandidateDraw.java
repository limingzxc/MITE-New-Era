package com.github.limingzxc.mitenewera.item.enchanting;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.LongUnaryOperator;

/** G02-20 / ADV-003. Draw only the first enchantment from caller-supplied item facts. */
public final class EnchantmentCandidateDraw {

    private EnchantmentCandidateDraw() {}

    public static final class Candidate<T> {

        private final T entry;
        private final boolean applicable;
        private final int minimumDifficulty;
        private final int weight;

        public Candidate(T entry, boolean applicable, int minimumDifficulty, int weight) {
            if (minimumDifficulty < 0 || weight <= 0) {
                throw new IllegalArgumentException("Expected nonnegative difficulty and positive weight");
            }
            this.entry = Objects.requireNonNull(entry, "entry");
            this.applicable = applicable;
            this.minimumDifficulty = minimumDifficulty;
            this.weight = weight;
        }
    }

    /**
     * Provisional contract: assign intervals in input order. For a nonempty eligible pool,
     * request one uniform ticket in [0, total weight), including for a single eligible entry.
     */
    public static <T> Optional<T> draw(long budget, List<Candidate<T>> candidates, LongUnaryOperator nextLong) {
        if (budget < 0) {
            throw new IllegalArgumentException("Expected a nonnegative budget");
        }
        Objects.requireNonNull(nextLong, "nextLong");
        List<Candidate<T>> eligible = new ArrayList<>();
        long total = 0;
        for (Candidate<T> candidate : candidates) {
            if (candidate.applicable && candidate.minimumDifficulty <= budget) {
                eligible.add(candidate);
                total += candidate.weight;
            }
        }
        if (eligible.isEmpty()) return Optional.empty();

        long ticket = nextLong.applyAsLong(total);
        if (ticket < 0 || ticket >= total) {
            throw new IllegalArgumentException("Draw outside [0, " + total + ")");
        }
        for (Candidate<T> candidate : eligible) {
            if (ticket < candidate.weight) return Optional.of(candidate.entry);
            ticket -= candidate.weight;
        }
        throw new AssertionError("No candidate for a valid ticket");
    }
}
