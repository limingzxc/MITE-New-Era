package com.github.limingzxc.mitenewera.livestock;

import java.util.Objects;

/** ADV-016/017: the outcome of offering one container to a livestock animal. */
public final class LivestockHandWatering {

    private final LivestockWellness wellness;
    private final boolean exchangeRequested;

    private LivestockHandWatering(LivestockWellness wellness, boolean exchangeRequested) {
        this.wellness = wellness;
        this.exchangeRequested = exchangeRequested;
    }

    public static LivestockHandWatering evaluate(LivestockWellness before, boolean waterContainer,
        float standardVolume) {
        Objects.requireNonNull(before, "before");
        if (!waterContainer || !before.isThirsty()) {
            return new LivestockHandWatering(before, false);
        }

        // Provisional: validate volume only for eligible offers and cap the resulting water at one.
        if (!Float.isFinite(standardVolume) || standardVolume <= 0f) {
            throw new IllegalArgumentException("standardVolume must be finite and positive");
        }
        float water = Math.min(1f, before.getWater() + .25f * standardVolume);
        LivestockWellness after = new LivestockWellness(before.getFood(), water, before.getFreedom());
        return new LivestockHandWatering(after, true);
    }

    public LivestockWellness getWellness() {
        return wellness;
    }

    /** Requests replacing one water container with one empty container. False leaves the item untouched. */
    public boolean requestsEmptyContainer() {
        return exchangeRequested;
    }
}
