package com.github.limingzxc.mitenewera.item.enchanting;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.LongUnaryOperator;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/** G02-30 / ADV-003. Ordered picks and the budget left after one selection sequence. */
public final class EnchantmentSequence<T> {

    private final List<T> selected;
    private final EnchantmentBudget budget;

    private EnchantmentSequence(List<T> selected, EnchantmentBudget budget) {
        this.selected = Collections.unmodifiableList(selected);
        this.budget = budget;
    }

    /**
     * Start with an uncharged budget. Provisional contract: candidate facts stay consistent
     * throughout the sequence and each object occurs once, even when distinct objects compare equal.
     */
    public static <T> EnchantmentSequence<T> draw(EnchantmentBudget initial, List<T> candidates,
        BiPredicate<T, T> conflicts, Predicate<T> applicable, ToIntFunction<T> minimumDifficulty,
        ToIntFunction<T> weight, LongUnaryOperator nextLong) {
        if (initial.getEntryCount() != 0) {
            throw new IllegalArgumentException("Expected an uncharged budget");
        }
        List<T> remaining = new ArrayList<>(candidates);
        Set<T> unique = Collections.newSetFromMap(new IdentityHashMap<>());
        for (T entry : remaining) {
            if (!unique.add(entry)) throw new IllegalArgumentException("Repeated candidate reference");
        }

        List<T> selected = new ArrayList<>();
        EnchantmentBudget budget = initial;
        while (!budget.isStopped() && !remaining.isEmpty()) {
            EnchantmentBudgetDraw<T> step = EnchantmentBudgetDraw
                .draw(budget, selected, remaining, conflicts, applicable, minimumDifficulty, weight, nextLong);
            Optional<T> pick = step.getPicked();
            if (!pick.isPresent()) break;

            T picked = pick.get();
            selected.add(picked);
            remaining.removeIf(entry -> entry == picked);
            budget = step.getBudget();
        }
        return new EnchantmentSequence<>(selected, budget);
    }

    public List<T> getSelected() {
        return selected;
    }

    public EnchantmentBudget getBudget() {
        return budget;
    }
}
