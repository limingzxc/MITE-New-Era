package com.github.limingzxc.mitenewera.item.enchanting;

import java.util.Objects;
import java.util.function.IntUnaryOperator;

/** G02-18 / ADV-003. Resolve the level of one already selected enchantment. */
public final class EnchantmentLevelDraw {

    private EnchantmentLevelDraw() {}

    /**
     * Position is one-based. A multi-level enchantment can be selected at level one.
     * Supply a uniform bounded source such as Random::nextInt.
     */
    public static int draw(int position, int selectedLevel, boolean hasOtherCandidates, boolean multiLevel,
        IntUnaryOperator nextInt) {
        if (position < 1 || selectedLevel < 1) {
            throw new IllegalArgumentException("Position and selected level must be positive");
        }
        Objects.requireNonNull(nextInt, "nextInt");
        if (position > 2 || !hasOtherCandidates || !multiLevel) {
            return selectedLevel;
        }
        // Zero wins the coin flip. The redraw includes the original level.
        return sample(nextInt, 2) == 0 ? 1 + sample(nextInt, selectedLevel) : selectedLevel;
    }

    private static int sample(IntUnaryOperator nextInt, int bound) {
        int value = nextInt.applyAsInt(bound);
        if (value < 0 || value >= bound) {
            throw new IllegalArgumentException("Draw outside [0, " + bound + ")");
        }
        return value;
    }
}
