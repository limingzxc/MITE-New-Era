package com.github.limingzxc.mitenewera.world.portal;

import java.util.Optional;

import com.github.limingzxc.mitenewera.world.portal.OrdinaryPortalRules.Contact;
import com.github.limingzxc.mitenewera.world.portal.OrdinaryPortalRules.Step;
import com.github.limingzxc.mitenewera.world.portal.PortalRouteRules.BaseCell;
import com.github.limingzxc.mitenewera.world.portal.PortalRouteRules.Dimension;

/** G04-14 / ADV-009, ADV-010. One server player update for an existing non-rune portal. */
public final class PortalTransitFlow {

    public enum Destination {
        OVERWORLD_SPAWN,
        OVERWORLD,
        UNDERWORLD,
        NETHER
    }

    private final Step step;
    private final Optional<Destination> request;

    private PortalTransitFlow(Step step, Optional<Destination> request) {
        this.step = step;
        this.request = request;
    }

    /** The caller carries only the counter and cooldown forward. Routing inputs are used only on trigger. */
    public static PortalTransitFlow update(int counter, int cooldown, Contact contact, boolean allowNether,
        boolean disableDamage, Dimension source, int frameBottomY, BaseCell... below) {
        Step step = OrdinaryPortalRules.step(counter, cooldown, contact, allowNether, disableDamage);
        if (!step.shouldTrigger()) {
            return new PortalTransitFlow(step, Optional.empty());
        }
        int marker = PortalRouteRules.destinationMarker(source, false, frameBottomY, below);
        return new PortalTransitFlow(step, Optional.of(destination(source, marker)));
    }

    private static Destination destination(Dimension source, int marker) {
        switch (marker) {
            case 0:
                return source == Dimension.OVERWORLD ? Destination.OVERWORLD_SPAWN : Destination.OVERWORLD;
            case 1:
                return Destination.UNDERWORLD;
            case 2:
                return Destination.NETHER;
            default:
                throw new IllegalArgumentException("Unexpected ordinary portal marker: " + marker);
        }
    }

    public int getCounter() {
        return step.getCounter();
    }

    public int getCooldown() {
        return step.getCooldown();
    }

    public Optional<Destination> getRequest() {
        return request;
    }
}
