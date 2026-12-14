package com.github.limingzxc.mitenewera.item.enchanting;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BiPredicate;

/** G02-21 / ADV-003. Remove candidates conflicting with any already selected enchantment. */
public final class EnchantmentConflicts {

    private EnchantmentConflicts() {}

    /**
     * The caller supplies conflicts in (selected entry, remaining candidate) order.
     * Provisional contract: return an ordered shallow copy without modifying either input.
     */
    public static <T> List<T> filter(List<T> selected, List<T> remaining, BiPredicate<T, T> conflicts) {
        Objects.requireNonNull(conflicts, "conflicts");
        List<T> survivors = new ArrayList<>(remaining);
        for (T entry : selected) {
            survivors.removeIf(candidate -> conflicts.test(entry, candidate));
        }
        return survivors;
    }
}
