package com.github.limingzxc.mitenewera.livestock;

/** ADV-018: one ordinary age update for cows, sheep, chickens and pigs. */
public final class LivestockAgeRules {

    private LivestockAgeRules() {}

    public static int advance(int age) {
        return age - Integer.signum(age);
    }
}
