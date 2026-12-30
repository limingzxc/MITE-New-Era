package com.github.limingzxc.mitenewera.brewing;

import java.util.ArrayList;
import java.util.List;

import com.github.limingzxc.mitenewera.brewing.SplashCandidateQuery.Box;
import com.github.limingzxc.mitenewera.brewing.SplashCandidateQuery.LivingQuery;
import com.github.limingzxc.mitenewera.brewing.SplashEffectDispatch.Requests;
import com.github.limingzxc.mitenewera.brewing.SplashEffectDispatch.Target;

/** Groups the caller's effects for one splash collision without applying them. */
public final class SplashEffectBatch {

    private SplashEffectBatch() {}

    /** One result per input position, including repeated effects and effects with no eligible targets. */
    public static <T> List<Result<T>> requests(Box bottle, LivingQuery<Target<T>> query, boolean playerThrower,
        boolean witchThrower, List<SplashEffectDispatch> effects) {
        // The first dispatch supplies the expanded box. Share observations, never eligibility decisions.
        LivingQuery<Target<T>> snapshot = new LivingQuery<Target<T>>() {

            private List<Target<T>> targets;

            @Override
            public Iterable<Target<T>> findLiving(Box searchBox) {
                if (targets == null) {
                    targets = new ArrayList<>();
                    query.findLiving(searchBox)
                        .forEach(targets::add);
                }
                return targets;
            }
        };

        List<Result<T>> results = new ArrayList<>(effects.size());
        for (SplashEffectDispatch effect : effects) {
            results.add(new Result<>(effect, effect.requests(bottle, snapshot, playerThrower, witchThrower)));
        }
        return results;
    }

    public static final class Result<T> {

        public final SplashEffectDispatch effect;
        public final Requests<T> requests;

        private Result(SplashEffectDispatch effect, Requests<T> requests) {
            this.effect = effect;
            this.requests = requests;
        }
    }
}
