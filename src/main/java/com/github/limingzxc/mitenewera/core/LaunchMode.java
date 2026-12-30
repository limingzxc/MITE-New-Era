package com.github.limingzxc.mitenewera.core;

/** The early loader and both proxies must select the same owners before Forge registers items. */
public final class LaunchMode {

    private static final boolean TRIAL = Boolean.getBoolean("mitenewera.copperCamp")
        || Boolean.getBoolean("mitenewera.trialFixtures");

    private LaunchMode() {}

    public static boolean trial() {
        return TRIAL;
    }

    public static boolean survival() {
        return !TRIAL;
    }
}
