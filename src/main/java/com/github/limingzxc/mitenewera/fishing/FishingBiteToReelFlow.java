package com.github.limingzxc.mitenewera.fishing;

import java.util.OptionalInt;
import java.util.Random;
import java.util.function.BooleanSupplier;

/** G03-22 / ADV-020 through ADV-022. The caller supplies both actions with no intervening tick or hooked entity. */
public final class FishingBiteToReelFlow {

    private FishingBiteToReelFlow() {}

    public static final class Result {

        public final OptionalInt initialWindow;
        public final FishingReelFlow.Result reelResult;

        private Result(OptionalInt initialWindow, FishingReelFlow.Result reelResult) {
            this.initialWindow = initialWindow;
            this.reelResult = reelResult;
        }
    }

    /** Starts without a window. The two actions have separate hotbar observations. */
    public static Result checkThenReel(FishingWaterRules.Environment water, FishingBiteRules.Facts biteFacts,
        Random random, boolean inGround, boolean rawWormAtReel, BooleanSupplier directOrdinary,
        FishingSpeciesRules.Environment speciesEnvironment) {
        OptionalInt window = FishingBiteFlow.check(water, biteFacts, random);
        FishingReelFlow.Result reel = FishingReelFlow
            .reelIn(window.orElse(0), false, inGround, rawWormAtReel, directOrdinary, speciesEnvironment);
        return new Result(window, reel);
    }
}
