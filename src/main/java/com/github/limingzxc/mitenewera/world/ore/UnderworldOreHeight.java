package com.github.limingzxc.mitenewera.world.ore;

import java.util.Objects;
import java.util.function.IntUnaryOperator;

/** G04-07 / WORLD-016. Samples the absolute starting Y for an already classified underground deposit. */
public final class UnderworldOreHeight {

    private static final int FULL_HEIGHT = 256;
    private static final int LOW_HEIGHT = 16;

    private UnderworldOreHeight() {}

    public enum Kind {
        ADAMANTIUM,
        OTHER_ORE,
        NON_ORE
    }

    /** The offset changes the low draw's exclusive bound only. Supply a bounded source such as Random::nextInt. */
    public static int sampleY(Kind kind, int offset, IntUnaryOperator nextInt) {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(nextInt, "nextInt");
        validateOffset(offset);
        if (offset == 0 || kind == Kind.NON_ORE) {
            return draw(nextInt, FULL_HEIGHT);
        }
        // WORLD-016 specifies 75% for other ores. The bucket numbering is a local convention.
        boolean low = kind == Kind.ADAMANTIUM || draw(nextInt, 4) < 3;
        return draw(nextInt, low ? LOW_HEIGHT + offset : FULL_HEIGHT);
    }

    static void validateOffset(int offset) {
        if (offset <= -LOW_HEIGHT || offset > FULL_HEIGHT - LOW_HEIGHT) {
            throw new IllegalArgumentException("Low range must fit within the world height");
        }
    }

    private static int draw(IntUnaryOperator nextInt, int bound) {
        int value = nextInt.applyAsInt(bound);
        if (value < 0 || value >= bound) throw new IllegalArgumentException("Draw outside [0, " + bound + ")");
        return value;
    }
}
