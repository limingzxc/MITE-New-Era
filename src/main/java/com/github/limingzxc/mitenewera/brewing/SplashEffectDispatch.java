package com.github.limingzxc.mitenewera.brewing;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

import com.github.limingzxc.mitenewera.brewing.SplashCandidateQuery.Box;
import com.github.limingzxc.mitenewera.brewing.SplashCandidateQuery.LivingQuery;

/** ADV-007. The caller identifies one effect and retains responsibility for applying it. */
public final class SplashEffectDispatch {

    private final boolean badEffect;
    private final boolean instant;
    private final int positiveMatch;
    private final int amplifier;
    private final double effectiveness;

    private SplashEffectDispatch(boolean badEffect, boolean instant, int positiveMatch, int amplifier,
        double effectiveness) {
        this.badEffect = badEffect;
        this.instant = instant;
        this.positiveMatch = positiveMatch;
        this.amplifier = amplifier;
        this.effectiveness = effectiveness;
    }

    public static SplashEffectDispatch instant(boolean badEffect) {
        return new SplashEffectDispatch(badEffect, true, 0, 0, 0);
    }

    public static SplashEffectDispatch duration(boolean badEffect, int positiveMatch, int amplifier,
        double effectiveness) {
        return new SplashEffectDispatch(badEffect, false, positiveMatch, amplifier, effectiveness);
    }

    /** The selected batch owns the expanded query and all eligibility decisions for this collision. */
    public <T> Requests<T> requests(Box bottle, LivingQuery<Target<T>> query, boolean playerThrower,
        boolean witchThrower) {
        if (instant) {
            LivingQuery<SplashInstantBatch.Target<T>> targets = adapt(
                query,
                t -> new SplashInstantBatch.Target<>(
                    t.living,
                    new InstantSplashRules(playerThrower, t.sameAsThrower, witchThrower, t.wolf, t.witchAlly),
                    t.distanceSquared,
                    t.directHit));
            return new Requests<>(Collections.emptyList(), SplashInstantBatch.requests(bottle, targets, badEffect));
        }

        LivingQuery<SplashDurationBatch.Target<T>> targets = adapt(
            query,
            t -> new SplashDurationBatch.Target<>(
                t.living,
                new SplashCandidate(playerThrower, t.sameAsThrower, witchThrower, t.wolf, t.witchAlly),
                t.distanceSquared,
                t.directHit));
        return new Requests<>(
            SplashDurationBatch.requests(bottle, targets, badEffect, positiveMatch, amplifier, effectiveness),
            Collections.emptyList());
    }

    private static <T, U> LivingQuery<U> adapt(LivingQuery<Target<T>> query, Function<Target<T>, U> convert) {
        return box -> {
            List<U> targets = new ArrayList<>();
            for (Target<T> target : query.findLiving(box)) {
                targets.add(convert.apply(target));
            }
            return targets;
        };
    }

    public static final class Target<T> {

        private final T living;
        private final boolean sameAsThrower;
        private final boolean wolf;
        private final boolean witchAlly;
        private final double distanceSquared;
        private final boolean directHit;

        public Target(T living, boolean sameAsThrower, boolean wolf, boolean witchAlly, double distanceSquared,
            boolean directHit) {
            this.living = living;
            this.sameAsThrower = sameAsThrower;
            this.wolf = wolf;
            this.witchAlly = witchAlly;
            this.distanceSquared = distanceSquared;
            this.directHit = directHit;
        }
    }

    public static final class Requests<T> {

        public final List<SplashDurationBatch.Request<T>> durations;
        public final List<SplashInstantBatch.Request<T>> instants;

        private Requests(List<SplashDurationBatch.Request<T>> durations, List<SplashInstantBatch.Request<T>> instants) {
            this.durations = durations;
            this.instants = instants;
        }
    }
}
