package com.github.limingzxc.mitenewera.livestock;

import java.util.Objects;
import java.util.OptionalInt;

/** ADV-016 to ADV-018: the outcome of one hand-feeding attempt, without applying it to the animal. */
public final class LivestockHandFeeding {

    private final LivestockWellness wellness;
    private final OptionalInt requestedLoveTicks;

    private LivestockHandFeeding(LivestockWellness wellness, OptionalInt requestedLoveTicks) {
        this.wellness = wellness;
        this.requestedLoveTicks = requestedLoveTicks;
    }

    public static LivestockHandFeeding evaluate(LivestockBreedingRules species, LivestockHandFeedItem item,
        LivestockWellness before, boolean confirmedEaten, boolean atFullHealth) {
        Objects.requireNonNull(before, "before");
        if (!item.isAcceptedBy(species) || !confirmedEaten) {
            return new LivestockHandFeeding(before, OptionalInt.empty());
        }

        // Provisional: cap food at one and check wellness on the updated snapshot.
        float food = Math.min(1f, before.getFood() + .5f);
        LivestockWellness after = new LivestockWellness(food, before.getWater(), before.getFreedom());
        // None of the eligible hand foods is rotten flesh.
        OptionalInt ticks = LivestockLoveRules.requestedLoveTicksAfterEating(species, false, after, atFullHealth);
        return new LivestockHandFeeding(after, ticks);
    }

    public LivestockWellness getWellness() {
        return wellness;
    }

    /** Empty leaves the current timer untouched. */
    public OptionalInt getRequestedLoveTicks() {
        return requestedLoveTicks;
    }
}
