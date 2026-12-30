package com.github.limingzxc.mitenewera.world.ore;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.function.DoubleSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

import com.github.limingzxc.mitenewera.world.ore.OreAttemptRules.Resource;
import com.github.limingzxc.mitenewera.world.ore.OverworldOreStart.Column;
import com.github.limingzxc.mitenewera.world.ore.OverworldVeinExpansion.Directions;
import com.github.limingzxc.mitenewera.world.ore.OverworldVeinExpansion.Grid;
import com.github.limingzxc.mitenewera.world.ore.OverworldVeinSize.Promotion;

/** WORLD-014/015/017. One resource in the chunk supplied by the caller's column picker. */
public final class OverworldOreBatchPlacement {

    private OverworldOreBatchPlacement() {}

    /**
     * Keep one result per attempt, with an empty Optional for a missed gate.
     * Finish placement before the next gate so the supplied predicates can observe earlier writes.
     */
    public static List<Optional<OverworldVeinPlacement>> place(Resource resource, Random gateRandom,
        Supplier<Column> pickColumn, DoubleSupplier heightRandom, Predicate<OverworldOreStart> exists,
        Predicate<OverworldOreStart> isTargetBlock, Random sizeRandom, Promotion promotion, Grid grid,
        Directions directions) {
        int budget = resource.overworldBudget()
            .orElse(0);
        List<Optional<OverworldVeinPlacement>> results = new ArrayList<>(budget);
        for (int i = 0; i < budget; i++) {
            results.add(
                OverworldOreAttemptPlacement.attempt(
                    resource,
                    gateRandom,
                    pickColumn,
                    heightRandom,
                    exists,
                    isTargetBlock,
                    sizeRandom,
                    promotion,
                    grid,
                    directions));
        }
        return results;
    }
}
