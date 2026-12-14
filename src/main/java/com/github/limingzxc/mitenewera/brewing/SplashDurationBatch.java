package com.github.limingzxc.mitenewera.brewing;

import java.util.ArrayList;
import java.util.List;

import com.github.limingzxc.mitenewera.brewing.SplashCandidateQuery.Box;
import com.github.limingzxc.mitenewera.brewing.SplashCandidateQuery.LivingQuery;
import com.github.limingzxc.mitenewera.player.effect.SplashDurationRules.Result;

/** ADV-007 for one server-side collision and one caller-selected timed effect. */
public final class SplashDurationBatch {

    private SplashDurationBatch() {}

    /** Returns requests in query order for now. The caller retains the effect identity and owns application. */
    public static <T> List<Request<T>> requests(Box bottle, LivingQuery<Target<T>> query, boolean badEffect,
        int positiveMatch, int amplifier, double effectiveness) {
        List<Target<T>> targets = SplashCandidateQuery.collect(bottle, query, target -> target.distanceSquared);
        List<Request<T>> requests = new ArrayList<>();
        for (Target<T> target : targets) {
            target.candidate
                .applicableDuration(
                    badEffect,
                    positiveMatch,
                    amplifier,
                    effectiveness,
                    target.distanceSquared,
                    target.directHit)
                .ifPresent(duration -> requests.add(new Request<>(target.living, amplifier, duration)));
        }
        return requests;
    }

    /** One observation shared by range selection and duration calculation. */
    public static final class Target<T> {

        private final T living;
        private final SplashCandidate candidate;
        private final double distanceSquared;
        private final boolean directHit;

        public Target(T living, SplashCandidate candidate, double distanceSquared, boolean directHit) {
            this.living = living;
            this.candidate = candidate;
            this.distanceSquared = distanceSquared;
            this.directHit = directHit;
        }
    }

    public static final class Request<T> {

        public final T target;
        public final int amplifier;
        public final Result duration;

        private Request(T target, int amplifier, Result duration) {
            this.target = target;
            this.amplifier = amplifier;
            this.duration = duration;
        }
    }
}
