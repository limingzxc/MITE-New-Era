package com.github.limingzxc.mitenewera.world.ore;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

import com.github.limingzxc.mitenewera.world.ore.OreAttemptRules.Resource;
import com.github.limingzxc.mitenewera.world.ore.OverworldOreStart.Column;

/** WORLD-014 / WORLD-015. One resource in the chunk supplied by the caller's column picker. */
public final class OverworldOreBatch {

    private OverworldOreBatch() {}

    /** Complete each attempt before the next gate. Keep all hits in order, including repeated positions. */
    public static List<OverworldOreStart> starts(Resource resource, Random gateRandom, Supplier<Column> pickColumn,
        DoubleSupplier heightRandom) {
        int budget = resource.overworldBudget()
            .orElse(0);
        List<OverworldOreStart> starts = new ArrayList<>();
        for (int i = 0; i < budget; i++) {
            OverworldOreStart.attempt(resource, gateRandom, pickColumn, heightRandom)
                .ifPresent(starts::add);
        }
        return starts;
    }
}
