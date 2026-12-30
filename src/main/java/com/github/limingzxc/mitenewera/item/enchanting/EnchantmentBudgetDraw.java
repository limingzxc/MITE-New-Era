package com.github.limingzxc.mitenewera.item.enchanting;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.LongUnaryOperator;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

import com.github.limingzxc.mitenewera.item.enchanting.EnchantmentCandidateDraw.Candidate;

/** G02-28 / ADV-003. One draw and its resulting budget. */
public final class EnchantmentBudgetDraw<T> {

    private final Optional<T> picked;
    private final EnchantmentBudget budget;

    private EnchantmentBudgetDraw(Optional<T> picked, EnchantmentBudget budget) {
        this.picked = picked;
        this.budget = budget;
    }

    /**
     * The caller supplies a budget already charged for selected, and remaining excludes those entries.
     * Provisional contract: candidate facts are consistent for each entry throughout this step.
     */
    public static <T> EnchantmentBudgetDraw<T> draw(EnchantmentBudget budget, List<T> selected, List<T> remaining,
        BiPredicate<T, T> conflicts, Predicate<T> applicable, ToIntFunction<T> minimumDifficulty,
        ToIntFunction<T> weight, LongUnaryOperator nextLong) {
        if (budget.isStopped()) return new EnchantmentBudgetDraw<>(Optional.empty(), budget);

        // The draw returns the original entry. Charge exactly the difficulty used to qualify that object.
        Map<T, Integer> costs = new IdentityHashMap<>();
        Function<T, Candidate<T>> candidateFor = entry -> {
            int cost = minimumDifficulty.applyAsInt(entry);
            costs.put(entry, cost);
            return new Candidate<>(entry, applicable.test(entry), cost, weight.applyAsInt(entry));
        };
        Optional<T> picked = CompatibleEnchantmentDraw
            .draw(budget.getRemaining(), selected, remaining, conflicts, candidateFor, nextLong);
        EnchantmentBudget after = picked.map(entry -> budget.charge(costs.get(entry)))
            .orElse(budget);
        return new EnchantmentBudgetDraw<>(picked, after);
    }

    public Optional<T> getPicked() {
        return picked;
    }

    public EnchantmentBudget getBudget() {
        return budget;
    }
}
