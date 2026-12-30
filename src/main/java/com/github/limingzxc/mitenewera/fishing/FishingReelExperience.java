package com.github.limingzxc.mitenewera.fishing;

import java.util.OptionalInt;
import java.util.function.IntSupplier;

import com.github.limingzxc.mitenewera.fishing.FishingReelRules.Requests;
import com.github.limingzxc.mitenewera.fishing.FishingReelRules.Result;

/** G03-34 / ADV-022. Adds a concrete XP request to one existing reel result without applying it. */
public final class FishingReelExperience {

    public final Result reel;

    /** Zero for an empty reel, absent when the catch is unresolved. */
    public final OptionalInt experience;

    private FishingReelExperience(Result reel, OptionalInt experience) {
        this.reel = reel;
        this.experience = experience;
    }

    /** Only a confirmed catch needs the caller's already sampled XP amount. */
    public static FishingReelExperience resolve(Result reel, IntSupplier experienceSource) {
        if (reel == null) throw new IllegalArgumentException("A reel result is required");
        if (!reel.requests.isPresent()) return new FishingReelExperience(reel, OptionalInt.empty());

        Requests requests = reel.requests.get();
        if (requests.fish == 0) return new FishingReelExperience(reel, OptionalInt.of(0));

        if (experienceSource == null) throw new IllegalArgumentException("A catch requires an XP source");
        int amount = experienceSource.getAsInt();
        if (amount < requests.minExperience || amount > requests.maxExperience) {
            throw new IllegalArgumentException("XP amount is outside the requested range");
        }
        return new FishingReelExperience(reel, OptionalInt.of(amount));
    }
}
