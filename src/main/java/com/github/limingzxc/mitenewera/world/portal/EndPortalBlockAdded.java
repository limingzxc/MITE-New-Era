package com.github.limingzxc.mitenewera.world.portal;

/** G04-19 / ADV-012. A removal request for one newly added End portal block. */
public final class EndPortalBlockAdded {

    private EndPortalBlockAdded() {}

    public static boolean shouldRemove(int currentDimension, boolean bossDefeated) {
        return !bossDefeated && currentDimension != 0;
    }
}
