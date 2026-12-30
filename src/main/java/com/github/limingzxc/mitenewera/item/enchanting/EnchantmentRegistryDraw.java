package com.github.limingzxc.mitenewera.item.enchanting;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.LongUnaryOperator;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

import com.github.limingzxc.mitenewera.item.enchanting.EnchantmentCandidateDraw.Candidate;

/** G02-31 / ADV-001, ADV-003. Draw the first enchantment from caller-supplied registry slots. */
public final class EnchantmentRegistryDraw {

    private EnchantmentRegistryDraw() {}

    /**
     * Provisional composition in slot order. Registry difficulty belongs to the book pool.
     * The caller supplies applicability and the minimum difficulty for this draw separately.
     */
    public static <T> Optional<T> drawFirst(long initialBudget, List<T> slots,
        ToIntFunction<? super T> rarityStandardWeight, ToIntFunction<? super T> difficulty,
        Predicate<? super T> applicable, ToIntFunction<? super T> minimumDifficulty, LongUnaryOperator nextLong) {
        Objects.requireNonNull(applicable, "applicable");
        Objects.requireNonNull(minimumDifficulty, "minimumDifficulty");
        List<EnchantmentBookCandidate<T>> pool = EnchantmentBookCandidate
            .fromRegistry(slots, rarityStandardWeight, difficulty);
        List<Candidate<T>> candidates = new ArrayList<>(pool.size());
        for (EnchantmentBookCandidate<T> candidate : pool) {
            T entry = candidate.getEnchantment();
            boolean applies = applicable.test(entry);
            int minimum = minimumDifficulty.applyAsInt(entry);
            candidates.add(new Candidate<>(entry, applies, minimum, candidate.getWeight()));
        }
        return EnchantmentCandidateDraw.draw(initialBudget, candidates, nextLong);
    }
}
