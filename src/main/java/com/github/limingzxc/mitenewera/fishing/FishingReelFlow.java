package com.github.limingzxc.mitenewera.fishing;

import java.util.Optional;
import java.util.function.BooleanSupplier;

import com.github.limingzxc.mitenewera.fishing.FishingSpeciesRules.Environment;
import com.github.limingzxc.mitenewera.fishing.FishingSpeciesRules.Species;

/** G03-18 / ADV-022. Resolves one reel without applying its requests. */
public final class FishingReelFlow {

    private FishingReelFlow() {}

    public static final class Result {

        public final FishingReelRules.Result reel;

        /** Absent for both empty and unresolved reels. The original requests distinguish these cases. */
        public final Optional<Species> species;

        private Result(FishingReelRules.Result reel, Optional<Species> species) {
            this.reel = reel;
            this.species = species;
        }
    }

    /** Only a known catch needs the caller's outcome of the initial ordinary-fish branch. */
    public static Result reelIn(int ticksCatchable, boolean hookedEntity, boolean inGround, boolean rawWormInHotbar,
        BooleanSupplier directOrdinary, Environment environment) {
        FishingReelRules.Result reel = FishingReelRules.reelIn(ticksCatchable, hookedEntity, inGround, rawWormInHotbar);
        if (!reel.requests.isPresent() || reel.requests.get().fish != 1) {
            return new Result(reel, Optional.empty());
        }
        Species species = FishingSpeciesRules.select(directOrdinary.getAsBoolean(), environment);
        return new Result(reel, Optional.of(species));
    }
}
