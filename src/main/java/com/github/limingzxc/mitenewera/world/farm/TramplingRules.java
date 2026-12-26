package com.github.limingzxc.mitenewera.world.farm;

import java.util.Objects;
import java.util.Random;

/** FARM-002. An eligible fall processes the plant before checking whether the soil can turn to dirt. */
public final class TramplingRules {

    private TramplingRules() {}

    public enum Actor {
        SLIME,
        PLAYER,
        OTHER
    }

    public enum Outcome {
        IGNORED,
        MISSED,
        SOIL_REMOVED,
        KEEP_FARMLAND,
        TURN_TO_DIRT
    }

    public interface Field {

        /** Dispatch once to the plant above, if present. */
        void tramplePlantAbove();

        /** Read after the plant handler. Return -1 if farmland is no longer present. */
        int farmlandMetadata();
    }

    public static Outcome onFall(boolean server, Actor actor, boolean mobGriefing, float fallDistance, Random random,
        Field field) {
        if (Objects.requireNonNull(actor, "actor") == Actor.SLIME || !server) return Outcome.IGNORED;
        if (!Float.isFinite(fallDistance) || fallDistance < 0f) {
            throw new IllegalArgumentException("Invalid fall distance");
        }
        Objects.requireNonNull(field, "field");
        if (random.nextFloat() >= fallDistance - .5f) return Outcome.MISSED;
        field.tramplePlantAbove();
        int metadata = field.farmlandMetadata();
        if (metadata == -1) return Outcome.SOIL_REMOVED;
        if (FarmlandRules.moisture(metadata) > 0 || FarmlandRules.fertilized(metadata)) return Outcome.KEEP_FARMLAND;
        return actor == Actor.PLAYER || mobGriefing ? Outcome.TURN_TO_DIRT : Outcome.KEEP_FARMLAND;
    }
}
