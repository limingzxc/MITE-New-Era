package com.github.limingzxc.mitenewera.item.enchanting;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiPredicate;
import java.util.function.LongUnaryOperator;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/** G02-35 / ADV-001, ADV-003. Draw one complete sequence from caller-supplied registry slots. */
public final class EnchantmentRegistrySequence {

    private EnchantmentRegistrySequence() {}

    /**
     * Start with an uncharged budget. Registry difficulty stays in the pool snapshot.
     * The caller supplies stable item facts, including the separate minimum used for selection and cost.
     */
    public static <T> EnchantmentSequence<T> draw(EnchantmentBudget initial, List<T> slots,
        ToIntFunction<? super T> rarityStandardWeight, ToIntFunction<? super T> difficulty,
        BiPredicate<T, T> conflicts, Predicate<T> applicable, ToIntFunction<T> minimumDifficulty,
        LongUnaryOperator nextLong) {
        Objects.requireNonNull(initial, "initial");
        Objects.requireNonNull(conflicts, "conflicts");
        Objects.requireNonNull(applicable, "applicable");
        Objects.requireNonNull(minimumDifficulty, "minimumDifficulty");
        Objects.requireNonNull(nextLong, "nextLong");

        List<EnchantmentBookCandidate<T>> pool = EnchantmentBookCandidate
            .fromRegistry(slots, rarityStandardWeight, difficulty);
        List<T> entries = new ArrayList<>(pool.size());
        // Keep slot order for tickets and distinguish equal objects just as EnchantmentSequence does.
        Map<T, Integer> weights = new IdentityHashMap<>(pool.size());
        for (EnchantmentBookCandidate<T> candidate : pool) {
            T entry = candidate.getEnchantment();
            entries.add(entry);
            weights.put(entry, candidate.getWeight());
        }
        return EnchantmentSequence
            .draw(initial, entries, conflicts, applicable, minimumDifficulty, weights::get, nextLong);
    }
}
