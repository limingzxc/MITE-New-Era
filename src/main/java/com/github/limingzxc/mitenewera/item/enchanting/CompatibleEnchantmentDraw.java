package com.github.limingzxc.mitenewera.item.enchanting;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.LongUnaryOperator;

import com.github.limingzxc.mitenewera.item.enchanting.EnchantmentCandidateDraw.Candidate;

/** G02-26 / ADV-003. Draw one more enchantment using the budget left after the previous pick. */
public final class CompatibleEnchantmentDraw {

    private CompatibleEnchantmentDraw() {}

    /**
     * The caller has already checked that selection may continue and removed selected entries from remaining.
     * The provisional adapter must wrap the supplied entry with its item applicability, difficulty and weight.
     */
    public static <T> Optional<T> draw(
        long remainingBudget,
        List<T> selected,
        List<T> remaining,
        BiPredicate<T, T> conflicts,
        Function<T, Candidate<T>> candidateFor,
        LongUnaryOperator nextLong) {
        List<T> survivors = EnchantmentConflicts.filter(selected, remaining, conflicts);
        List<Candidate<T>> candidates = new ArrayList<>(survivors.size());
        for (T entry : survivors) {
            candidates.add(candidateFor.apply(entry));
        }
        return EnchantmentCandidateDraw.draw(remainingBudget, candidates, nextLong);
    }
}
