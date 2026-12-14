package com.github.limingzxc.mitenewera.fishing;

import com.github.limingzxc.mitenewera.fishing.FishingSpeciesRules.Environment;
import com.github.limingzxc.mitenewera.fishing.FishingSpeciesRules.Species;

/** G03-26 / ADV-022. Samples the species of one fish already caught. */
public final class FishingSpeciesSampler {

    private FishingSpeciesSampler() {}

    /** Provisional project API: one equally likely index from 0 to 99, with 0 to 79 directly ordinary. */
    public static Species sample(int sampleIndex, Environment environment) {
        if (sampleIndex < 0 || sampleIndex >= 100) {
            throw new IllegalArgumentException("Fish sample index must be in [0, 99]");
        }
        return FishingSpeciesRules.select(sampleIndex < 80, environment);
    }
}
