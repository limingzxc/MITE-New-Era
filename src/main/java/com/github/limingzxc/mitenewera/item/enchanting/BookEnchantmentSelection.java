package com.github.limingzxc.mitenewera.item.enchanting;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.IntUnaryOperator;

/** G02-17 / ADV-003. A conversion request for an ordinary book carries exactly one generated entry. */
public final class BookEnchantmentSelection<T> {

    private static final int MAX_ENTRIES = 3;

    private final Optional<T> retained;

    private BookEnchantmentSelection(Optional<T> retained) {
        this.retained = retained;
    }

    /**
     * Each entry includes its already determined level. Leave the caller's list untouched.
     * Provisional sampling contract: only for multiple entries, draw once in [0, size).
     */
    public static <T> BookEnchantmentSelection<T> forOrdinaryBook(List<T> entries, IntUnaryOperator drawIndex) {
        Objects.requireNonNull(entries, "entries");
        Objects.requireNonNull(drawIndex, "drawIndex");
        int size = entries.size();
        if (size > MAX_ENTRIES) {
            throw new IllegalArgumentException("Expected at most three generated enchantments");
        }
        if (size == 0) return new BookEnchantmentSelection<>(Optional.empty());

        for (T entry : entries) {
            Objects.requireNonNull(entry, "entry");
        }
        int index = size == 1 ? 0 : drawIndex.applyAsInt(size);
        if (index < 0 || index >= size) {
            throw new IllegalArgumentException("Draw outside the generated enchantment list");
        }
        return new BookEnchantmentSelection<>(Optional.of(entries.get(index)));
    }

    public Optional<T> getRetained() {
        return retained;
    }

    public boolean requestsEnchantedBook() {
        return retained.isPresent();
    }
}
