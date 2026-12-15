package com.github.limingzxc.mitenewera.item.enchanting;

import java.util.List;
import java.util.Objects;
import java.util.function.BiPredicate;
import java.util.function.IntUnaryOperator;
import java.util.function.LongUnaryOperator;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/** G02-39 / ADV-001, ADV-003. Draw from sparse registry slots for an ordinary book. */
public final class BookEnchantmentRegistrySequence {

    private BookEnchantmentRegistrySequence() {}

    /**
     * The caller supplies an uncharged budget, stable facts and entries with levels already set.
     * The book index addresses only the entries picked in this sequence, in draw order.
     */
    public static <T> BookEnchantmentSelection<T> draw(EnchantmentBudget initial, List<T> slots,
        ToIntFunction<? super T> rarityStandardWeight, ToIntFunction<? super T> difficulty, BiPredicate<T, T> conflicts,
        Predicate<T> applicable, ToIntFunction<T> minimumDifficulty, LongUnaryOperator nextLong,
        IntUnaryOperator drawIndex) {
        Objects.requireNonNull(drawIndex, "drawIndex");
        EnchantmentSequence<T> sequence = EnchantmentRegistrySequence
            .draw(initial, slots, rarityStandardWeight, difficulty, conflicts, applicable, minimumDifficulty, nextLong);
        return BookEnchantmentSelection.forOrdinaryBook(sequence.getSelected(), drawIndex);
    }
}
