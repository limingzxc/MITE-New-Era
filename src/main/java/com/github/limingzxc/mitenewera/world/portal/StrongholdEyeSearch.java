package com.github.limingzxc.mitenewera.world.portal;

/** G04-18 / ADV-012. One Eye of Ender thrown into the air by a non-creative player. */
public final class StrongholdEyeSearch {

    private StrongholdEyeSearch() {}

    /** The caller retains the target for this throw and reports each outcome synchronously. */
    public interface Interaction {

        boolean findStronghold();

        /** Returns true only if the eye entity was actually spawned. */
        boolean trySpawnEye();

        void requestConsumption();
    }

    public static void throwInAir(int dimension, Interaction interaction) {
        if (dimension != 0 || !interaction.findStronghold()) {
            return;
        }
        if (interaction.trySpawnEye()) {
            interaction.requestConsumption();
        }
    }
}
