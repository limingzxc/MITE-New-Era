package com.github.limingzxc.mitenewera.livestock;

import java.util.OptionalDouble;
import java.util.OptionalInt;

/** ADV-019 sheep production and grazing are independent events. */
public final class SheepProduceRules {

    private SheepProduceRules() {}

    /** Returns only the remaining production. The check cannot restore wool. */
    public static int produceGoods(int production) {
        if (production < 0) {
            throw new IllegalArgumentException("Production must be nonnegative");
        }
        return 0;
    }

    /** One completed grazing event. The caller supplies the age category. */
    public static GrazingReward grazingReward(boolean child) {
        return new GrazingReward(child);
    }

    public static final class GrazingReward {

        private final boolean child;

        private GrazingReward(boolean child) {
            this.child = child;
        }

        public boolean isSheared() {
            return false;
        }

        /** Argument to addGrowth, absent for adults. Age advancement is outside this rule. */
        public OptionalInt getGrowthRequest() {
            return child ? OptionalInt.of(60) : OptionalInt.empty();
        }

        /** ADV-019 leaves the adult food increase ambiguous. Empty means unresolved. */
        public OptionalDouble getKnownFoodIncrease() {
            return child ? OptionalDouble.of(.5) : OptionalDouble.empty();
        }
    }
}
