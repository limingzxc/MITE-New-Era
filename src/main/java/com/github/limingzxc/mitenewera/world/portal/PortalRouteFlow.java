package com.github.limingzxc.mitenewera.world.portal;

import java.util.Optional;
import java.util.OptionalInt;

import com.github.limingzxc.mitenewera.world.portal.ObsidianFrameRules.Cell;
import com.github.limingzxc.mitenewera.world.portal.PortalRouteRules.BaseCell;
import com.github.limingzxc.mitenewera.world.portal.PortalRouteRules.Dimension;
import com.github.limingzxc.mitenewera.world.portal.RuneAddressRules.Corner;

/** G04-12 / ADV-008, ADV-009, ADV-011. Read-only decision for one candidate portal. */
public final class PortalRouteFlow {

    private PortalRouteFlow() {}

    /**
     * An empty result rejects creation before any routing inputs are used. For an eligible frame,
     * the caller supplies the four corners in address order and the samples below the bottom edge.
     */
    public static Optional<Route> evaluate(boolean inEnd, Cell[][] plane, Corner a, Corner b, Corner c, Corner d,
        Dimension source, int frameBottomY, BaseCell... below) {
        if (!ObsidianFrameRules.canCreate(inEnd, plane)) {
            return Optional.empty();
        }
        OptionalInt address = RuneAddressRules.encode(a, b, c, d);
        int marker = PortalRouteRules.destinationMarker(source, address.isPresent(), frameBottomY, below);
        return Optional.of(new Route(marker, address));
    }

    public static final class Route {

        private final int destinationMarker;
        private final OptionalInt runeAddress;

        private Route(int destinationMarker, OptionalInt runeAddress) {
            this.destinationMarker = destinationMarker;
            this.runeAddress = runeAddress;
        }

        public int getDestinationMarker() {
            return destinationMarker;
        }

        /** Ordinary portals have no address. A rune address of zero is present. */
        public OptionalInt getRuneAddress() {
            return runeAddress;
        }
    }
}
