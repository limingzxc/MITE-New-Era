package com.github.limingzxc.mitenewera.fishing;

import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.IntUnaryOperator;

/** G03-08 / ADV-022. Evaluates a successful bite or a single reel without changing the hook or player. */
public final class FishingReelRules {

    private FishingReelRules() {}

    /** Call once after a successful bite, with a bounded source such as Random::nextInt. */
    public static int windowAfterBite(IntUnaryOperator nextInt) {
        if (nextInt == null) throw new IllegalArgumentException("A random source is required");
        int draw = nextInt.applyAsInt(30);
        if (draw < 0 || draw >= 30) throw new IllegalArgumentException("Window draw must be in [0,30)");
        return draw + 10 + 20;
    }

    /** ADV-022 specifies an experience range without a sampling algorithm. */
    public static final class Requests {

        public final int fish;
        public final int minExperience;
        public final int maxExperience;
        public final int rawWormsToConsume;

        private Requests(int fish, int minExperience, int maxExperience, int rawWormsToConsume) {
            this.fish = fish;
            this.minExperience = minExperience;
            this.maxExperience = maxExperience;
            this.rawWormsToConsume = rawWormsToConsume;
        }
    }

    /** An absent value is unspecified. Known requests for an empty reel have zero counts. */
    public static final class Result {

        public final Optional<Requests> requests;
        public final OptionalInt rodDamage;

        private Result(Optional<Requests> requests, OptionalInt rodDamage) {
            this.requests = requests;
            this.rodDamage = rodDamage;
        }
    }

    public static Result reelIn(int ticksCatchable, boolean hookedEntity, boolean inGround, boolean rawWormInHotbar) {
        Optional<Requests> requests;
        OptionalInt damage;
        if (ticksCatchable > 0 && hookedEntity) {
            // No precedence is specified between an active fishing window and a hooked entity.
            requests = Optional.empty();
            damage = OptionalInt.empty();
        } else if (ticksCatchable > 0) {
            requests = Optional.of(new Requests(1, 1, 6, rawWormInHotbar ? 1 : 0));
            damage = OptionalInt.of(1);
        } else {
            requests = Optional.of(new Requests(0, 0, 0, 0));
            damage = hookedEntity ? OptionalInt.of(3) : OptionalInt.empty();
        }
        if (inGround) damage = OptionalInt.of(2);
        return new Result(requests, damage);
    }
}
