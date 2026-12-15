package com.github.limingzxc.mitenewera.livestock;

import java.util.Objects;

/** ADV-018: age-based love clearing for cows, sheep, chickens and pigs. */
public final class LivestockLoveClearRules {

    private LivestockLoveClearRules() {}

    /** Uses the caller's age snapshot. A false result makes no request about the love timer. */
    public static boolean shouldClearForAge(LivestockBreedingRules species, int ageAtCheck) {
        Objects.requireNonNull(species, "species");
        return ageAtCheck != 0;
    }
}
