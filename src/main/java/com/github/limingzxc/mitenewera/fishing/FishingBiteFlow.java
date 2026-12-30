package com.github.limingzxc.mitenewera.fishing;

import java.util.OptionalInt;
import java.util.Random;

import com.github.limingzxc.mitenewera.fishing.FishingBiteRules.Facts;
import com.github.limingzxc.mitenewera.fishing.FishingWaterRules.Environment;

/** G03-15 / ADV-020 through ADV-022. One attempt before a catchable window is active. */
public final class FishingBiteFlow {

    private FishingBiteFlow() {}

    /** Returns only the newly opened window in ticks. An ineligible environment or a miss opens no window. */
    public static OptionalInt check(Environment environment, Facts facts, Random random) {
        if (!FishingWaterRules.isEligible(environment, random)) return OptionalInt.empty();
        if (!FishingBiteRules.bites(facts, random::nextInt)) return OptionalInt.empty();
        return OptionalInt.of(FishingReelRules.windowAfterBite(random::nextInt));
    }
}
