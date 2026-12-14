package com.github.limingzxc.mitenewera.world.ore;

import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

import com.github.limingzxc.mitenewera.world.ore.OreAttemptRules.Resource;

/** WORLD-014 / WORLD-015. A candidate start for one Overworld attempt, before any placement. */
public final class OverworldOreStart {

    public final int x;
    public final int y;
    public final int z;

    private OverworldOreStart(Column column, int y) {
        this.x = column.x;
        this.y = y;
        this.z = column.z;
    }

    /** The caller selects both coordinates within the chunk and owns their coordinate system. */
    public static final class Column {

        private final int x;
        private final int z;

        public Column(int x, int z) {
            this.x = x;
            this.z = z;
        }
    }

    /** Check budget eligibility once. Only a hit selects a column, then samples its starting height. */
    public static Optional<OverworldOreStart> attempt(Resource resource, Random gateRandom, Supplier<Column> pickColumn,
        DoubleSupplier heightRandom) {
        if (!resource.overworldBudget()
            .isPresent() || !OreAttemptRules.passesGate(gateRandom)) {
            return Optional.empty();
        }
        Column column = Objects.requireNonNull(pickColumn.get(), "column");
        int y = OverworldOreHeightRules.sample(heightResource(resource), heightRandom);
        return Optional.of(new OverworldOreStart(column, y));
    }

    private static OverworldOreHeightRules.Resource heightResource(Resource resource) {
        switch (resource) {
            case INFESTED_STONE:
                return OverworldOreHeightRules.Resource.SILVERFISH_STONE;
            case LAPIS_LAZULI:
                return OverworldOreHeightRules.Resource.LAPIS;
            default:
                return OverworldOreHeightRules.Resource.valueOf(resource.name());
        }
    }
}
