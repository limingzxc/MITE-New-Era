package com.github.limingzxc.mitenewera.fishing;

import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.IntSupplier;

import com.github.limingzxc.mitenewera.fishing.FishingReelRules.Result;
import com.github.limingzxc.mitenewera.fishing.FishingSpeciesRules.Environment;
import com.github.limingzxc.mitenewera.fishing.FishingSpeciesRules.Species;

/** G03-36 / ADV-022. Combines the species and XP requests of one existing reel without applying them. */
public final class FishingCatchRewards {

    public final Result reel;
    public final Optional<Species> species;

    /** Zero for an empty reel, absent for an unresolved catch. Neither has a species. */
    public final OptionalInt experience;

    private FishingCatchRewards(FishingReelExperience xp, Optional<Species> species) {
        this.reel = xp.reel;
        this.experience = xp.experience;
        this.species = species;
    }

    /** Independent, already sampled values for a confirmed catch. Their read order is unspecified. */
    public static FishingCatchRewards resolve(Result reel, IntSupplier speciesIndex, IntSupplier experienceSource,
        Environment environment) {
        if (reel == null) throw new IllegalArgumentException("A reel result is required");
        if (!reel.requests.isPresent() || reel.requests.get().fish != 1) {
            return new FishingCatchRewards(FishingReelExperience.resolve(reel, experienceSource), Optional.empty());
        }

        if (speciesIndex == null || experienceSource == null) {
            throw new IllegalArgumentException("A catch requires both a species index and an XP source");
        }
        int index = speciesIndex.getAsInt();
        FishingReelExperience xp = FishingReelExperience.resolve(reel, experienceSource);
        return new FishingCatchRewards(xp, Optional.of(FishingSpeciesSampler.sample(index, environment)));
    }
}
