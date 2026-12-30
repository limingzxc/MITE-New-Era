package com.github.limingzxc.mitenewera.world.portal;

import java.util.Objects;

/** G04-04 / ADV-008, ADV-009. The caller supplies a valid frame's rune classification and base samples. */
public final class PortalRouteRules {

    private static final int RUNE_FLAG = 8;
    private static final int MAX_BOTTOM_Y = 8;

    private PortalRouteRules() {}

    /** Logical dimensions with their portal metadata markers, independent of host dimension IDs. */
    public enum Dimension {

        OVERWORLD(0),
        UNDERWORLD(1),
        NETHER(2);

        private final int marker;

        Dimension(int marker) {
            this.marker = marker;
        }
    }

    public enum BlockKind {
        BEDROCK,
        MANTLE_OR_CORE,
        OTHER
    }

    /** One block directly below the bottom face of the frame. */
    public static final class BaseCell {

        private final BlockKind block;
        private final int metadata;

        public BaseCell(BlockKind block, int metadata) {
            this.block = Objects.requireNonNull(block, "block");
            this.metadata = metadata;
        }

        private boolean matches(Dimension source) {
            switch (source) {
                case OVERWORLD:
                    return block == BlockKind.BEDROCK;
                case UNDERWORLD:
                    return block == BlockKind.MANTLE_OR_CORE && metadata == 0;
                case NETHER:
                    return block == BlockKind.MANTLE_OR_CORE && metadata == 1;
                default:
                    throw new IllegalArgumentException("Unsupported portal dimension: " + source);
            }
        }
    }

    /** The height is the lowest frame Y, one above the sampled cells. */
    public static boolean touchesBottom(Dimension source, int frameBottomY, BaseCell... below) {
        Objects.requireNonNull(source, "source");
        if (frameBottomY > MAX_BOTTOM_Y) {
            return false;
        }
        for (BaseCell cell : below) {
            if (cell.matches(source)) {
                return true;
            }
        }
        return false;
    }

    public static int destinationMarker(Dimension source, boolean runeGate, int frameBottomY, BaseCell... below) {
        if (runeGate) {
            return RUNE_FLAG | source.marker;
        }
        if (source == Dimension.NETHER) {
            return Dimension.UNDERWORLD.marker;
        }
        if (!touchesBottom(source, frameBottomY, below)) {
            return Dimension.OVERWORLD.marker;
        }
        return source == Dimension.OVERWORLD ? Dimension.UNDERWORLD.marker : Dimension.NETHER.marker;
    }
}
