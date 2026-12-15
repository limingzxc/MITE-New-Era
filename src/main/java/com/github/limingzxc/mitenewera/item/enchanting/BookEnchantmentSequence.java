package com.github.limingzxc.mitenewera.item.enchanting;

import java.util.List;
import java.util.Objects;
import java.util.function.BiPredicate;
import java.util.function.IntUnaryOperator;
import java.util.function.LongUnaryOperator;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/** G02-32 / ADV-003. Draw the enchantments for an ordinary book and retain at most one. */
public final class BookEnchantmentSequence {

    private BookEnchantmentSequence() {}

    /**
     * The caller supplies an uncharged budget and stable candidates with their levels already set.
     * Only the entries actually drawn, in draw order, participate in the final index choice.
     */
    public static <T> BookEnchantmentSelection<T> draw(EnchantmentBudget initial, List<T> candidates,
        BiPredicate<T, T> conflicts, Predicate<T> applicable, ToIntFunction<T> minimumDifficulty,
        ToIntFunction<T> weight, LongUnaryOperator nextLong, IntUnaryOperator drawIndex) {
        Objects.requireNonNull(nextLong, "nextLong");
        Objects.requireNonNull(drawIndex, "drawIndex");
        EnchantmentSequence<T> sequence = EnchantmentSequence
            .draw(initial, candidates, conflicts, applicable, minimumDifficulty, weight, nextLong);
        return BookEnchantmentSelection.forOrdinaryBook(sequence.getSelected(), drawIndex);
    }
}
