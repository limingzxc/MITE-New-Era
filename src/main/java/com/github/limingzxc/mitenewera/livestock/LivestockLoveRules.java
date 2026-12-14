package com.github.limingzxc.mitenewera.livestock;

import java.util.Objects;
import java.util.OptionalInt;

/** ADV-016 and ADV-018 for one completed server-side meal. */
public final class LivestockLoveRules {

    private static final int LOVE_TICKS = 600;

    private LivestockLoveRules() {}

    /** The four species share this rule. An empty result leaves any existing love timer alone. */
    public static OptionalInt requestedLoveTicksAfterEating(LivestockBreedingRules species, boolean ateRottenFlesh,
        LivestockWellness afterEating, boolean atFullHealth) {
        Objects.requireNonNull(species, "species");
        if (ateRottenFlesh || !afterEating.isWell() || !atFullHealth) {
            return OptionalInt.empty();
        }
        return OptionalInt.of(LOVE_TICKS);
    }
}
