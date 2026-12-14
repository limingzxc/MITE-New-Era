package com.github.limingzxc.mitenewera.world.portal;

/** G04-16 / ADV-012. One use of an Eye of Ender on an End portal frame. */
public final class EndPortalFrameEye {

    private EndPortalFrameEye() {}

    /** The caller owns the frame and stack. Insertion must be visible to the subsequent check. */
    public interface Interaction {

        void insertEye();

        void consumeOneEye();

        FrameCheck checkFrame();

        void requestPortal3x3();
    }

    /** Facts from one inspection after insertion, without any assumptions about orientation. */
    public static final class FrameCheck {

        private final boolean complete;

        public FrameCheck(boolean threeSidesHaveFrames, boolean threeSidesHaveEyes, boolean oppositeHasFrames,
            boolean oppositeHasEyes) {
            complete = threeSidesHaveFrames && threeSidesHaveEyes && oppositeHasFrames && oppositeHasEyes;
        }
    }

    public static void rightClick(boolean serverSide, boolean creative, boolean hasEye, Interaction interaction) {
        if (!serverSide || hasEye) {
            return;
        }
        interaction.insertEye();
        if (!creative) {
            interaction.consumeOneEye();
        }
        if (interaction.checkFrame().complete) {
            interaction.requestPortal3x3();
        }
    }
}
