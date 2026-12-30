package com.github.limingzxc.mitenewera.item.enchanting;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.ToIntFunction;

/** G02-29 / ADV-001. A registered enchantment and its facts for the book pool. */
public final class EnchantmentBookCandidate<T> {

    private final T enchantment;
    private final int weight;
    private final int difficulty;

    private EnchantmentBookCandidate(T enchantment, int weight, int difficulty) {
        this.enchantment = enchantment;
        this.weight = weight;
        this.difficulty = difficulty;
    }

    /**
     * Provisional contract: copy occupied slots in input order, reading both values verbatim.
     * This projection does not interpret difficulty as a threshold for a draw.
     */
    public static <T> List<EnchantmentBookCandidate<T>> fromRegistry(List<T> slots,
        ToIntFunction<? super T> rarityStandardWeight, ToIntFunction<? super T> difficulty) {
        Objects.requireNonNull(slots, "slots");
        Objects.requireNonNull(rarityStandardWeight, "rarityStandardWeight");
        Objects.requireNonNull(difficulty, "difficulty");

        List<EnchantmentBookCandidate<T>> pool = new ArrayList<>();
        for (T enchantment : slots) {
            if (enchantment == null) continue;
            int weight = rarityStandardWeight.applyAsInt(enchantment);
            pool.add(new EnchantmentBookCandidate<>(enchantment, weight, difficulty.applyAsInt(enchantment)));
        }
        return pool;
    }

    public T getEnchantment() {
        return enchantment;
    }

    public int getWeight() {
        return weight;
    }

    public int getDifficulty() {
        return difficulty;
    }
}
