package com.github.limingzxc.mitenewera.brewing;

import java.util.ArrayList;
import java.util.List;

import com.github.limingzxc.mitenewera.brewing.SplashCandidateQuery.Box;
import com.github.limingzxc.mitenewera.brewing.SplashCandidateQuery.LivingQuery;

/** ADV-007 for a single instant effect after one server-side splash collision. */
public final class SplashInstantBatch {

    private SplashInstantBatch() {}

    /** The caller owns the effect and its application. Only eligible targets and their factors are returned. */
    public static <T> List<Request<T>> requests(Box bottle, LivingQuery<Target<T>> query, boolean badEffect) {
        List<Target<T>> candidates = SplashCandidateQuery.collect(bottle, query, target -> target.distanceSquared);
        List<Request<T>> requests = new ArrayList<>();
        for (Target<T> candidate : candidates) {
            candidate.rules.requestedFactor(badEffect, candidate.distanceSquared, candidate.directHit)
                .ifPresent(factor -> requests.add(new Request<>(candidate.living, factor)));
        }
        return requests;
    }

    /** Range selection and attenuation use the same observation of the target. */
    public static final class Target<T> {

        private final T living;
        private final InstantSplashRules rules;
        private final double distanceSquared;
        private final boolean directHit;

        public Target(T living, InstantSplashRules rules, double distanceSquared, boolean directHit) {
            this.living = living;
            this.rules = rules;
            this.distanceSquared = distanceSquared;
            this.directHit = directHit;
        }
    }

    public static final class Request<T> {

        public final T target;
        public final double factor;

        private Request(T target, double factor) {
            this.target = target;
            this.factor = factor;
        }
    }
}
