package com.github.limingzxc.mitenewera.world.spawn;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

import com.github.limingzxc.mitenewera.world.time.WorldClockSnapshot;

/** WORLD-010 selection for the supported overworld candidates at one position. */
public final class OverworldCandidateSelectionRules {

    private static final int MAX_DRAWS = 16;

    private OverworldCandidateSelectionRules() {}

    public enum Candidate {
        WIGHT,
        REVENANT,
        VAMPIRE_BAT,
        NIGHTWING,
        BONE_LORD,
        INVISIBLE_STALKER,
        DEMON_SPIDER,
        PHASE_SPIDER,
        HELLHOUND,
        SHADOW
    }

    /** Provisional compatibility policy: without a desert fact, Shadow keeps its normal height limit. */
    public static Optional<Candidate> select(WorldClockSnapshot snapshot, int y, boolean frozenBiome,
        Supplier<Candidate> weightedDraw) {
        return select(snapshot, y, frozenBiome, false, weightedDraw);
    }

    /**
     * Each call to weightedDraw supplies one non-null candidate from the caller's local table.
     * Wight uses the frozen biome fact and Shadow uses the independent desert biome fact.
     * Returns the first candidate to pass its height check, or empty after 16 rejections.
     */
    public static Optional<Candidate> select(WorldClockSnapshot snapshot, int y, boolean frozenBiome,
        boolean desertBiome, Supplier<Candidate> weightedDraw) {
        if (snapshot.getDimensionId() != 0) {
            throw new IllegalArgumentException("An overworld snapshot is required");
        }

        for (int draw = 0; draw < MAX_DRAWS; draw++) {
            Candidate candidate = Objects.requireNonNull(weightedDraw.get(), "candidate");
            if (passesHeight(candidate, snapshot, y, frozenBiome, desertBiome)) {
                return Optional.of(candidate);
            }
        }
        return Optional.empty();
    }

    private static boolean passesHeight(Candidate candidate, WorldClockSnapshot snapshot, int y, boolean frozenBiome,
        boolean desertBiome) {
        switch (candidate) {
            case WIGHT:
                return WightCandidateHeightRules.evaluate(snapshot, y, frozenBiome)
                    == WightCandidateHeightRules.Result.ELIGIBLE;
            case REVENANT:
                return RevenantCandidateHeightRules.evaluate(snapshot, y)
                    == RevenantCandidateHeightRules.Result.ELIGIBLE;
            case VAMPIRE_BAT:
                return VampireBatCandidateHeightRules.evaluate(snapshot, y)
                    == VampireBatCandidateHeightRules.Result.ELIGIBLE;
            case NIGHTWING:
                return NightwingCandidateHeightRules.evaluate(snapshot, y)
                    == NightwingCandidateHeightRules.Result.ELIGIBLE;
            case BONE_LORD:
                return BoneLordCandidateHeightRules.evaluate(snapshot, y)
                    == BoneLordCandidateHeightRules.Result.ELIGIBLE;
            case INVISIBLE_STALKER:
                return InvisibleStalkerCandidateHeightRules.evaluate(snapshot, y)
                    == InvisibleStalkerCandidateHeightRules.Result.ELIGIBLE;
            case DEMON_SPIDER:
                return FixedHeightCandidate.DEMON_SPIDER.evaluate(snapshot, y) == FixedHeightCandidate.Result.ELIGIBLE;
            case PHASE_SPIDER:
                return FixedHeightCandidate.PHASE_SPIDER.evaluate(snapshot, y) == FixedHeightCandidate.Result.ELIGIBLE;
            case HELLHOUND:
                return FixedHeightCandidate.HELLHOUND.evaluate(snapshot, y) == FixedHeightCandidate.Result.ELIGIBLE;
            case SHADOW:
                return ShadowCandidateHeightRules.evaluate(snapshot, y, desertBiome)
                    == ShadowCandidateHeightRules.Result.ELIGIBLE;
            default:
                throw new AssertionError(candidate);
        }
    }
}
