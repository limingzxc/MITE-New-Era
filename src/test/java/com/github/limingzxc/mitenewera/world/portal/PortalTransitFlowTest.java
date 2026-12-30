package com.github.limingzxc.mitenewera.world.portal;

import static com.github.limingzxc.mitenewera.world.portal.OrdinaryPortalRules.Contact.OUTSIDE;
import static com.github.limingzxc.mitenewera.world.portal.OrdinaryPortalRules.Contact.collision;
import static com.github.limingzxc.mitenewera.world.portal.PortalRouteRules.Dimension.NETHER;
import static com.github.limingzxc.mitenewera.world.portal.PortalRouteRules.Dimension.OVERWORLD;
import static com.github.limingzxc.mitenewera.world.portal.PortalRouteRules.Dimension.UNDERWORLD;
import static com.github.limingzxc.mitenewera.world.portal.PortalTransitFlow.update;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.util.Optional;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.portal.OrdinaryPortalRules.Contact;
import com.github.limingzxc.mitenewera.world.portal.PortalRouteRules.BaseCell;
import com.github.limingzxc.mitenewera.world.portal.PortalRouteRules.BlockKind;
import com.github.limingzxc.mitenewera.world.portal.PortalTransitFlow.Destination;

public class PortalTransitFlowTest {

    private static final Contact FREE = collision(false, false);
    private static final BaseCell BEDROCK = new BaseCell(BlockKind.BEDROCK, 15);
    private static final BaseCell MANTLE = new BaseCell(BlockKind.MANTLE_OR_CORE, 0);
    private static final BaseCell CORE = new BaseCell(BlockKind.MANTLE_OR_CORE, 1);

    @Test
    public void continuousContactRequestsOnceOnUpdateEightyOne() {
        int counter = 0;
        int cooldown = 0;
        for (int tick = 1; tick <= 82; tick++) {
            PortalTransitFlow result = update(counter, cooldown, FREE, true, false, OVERWORLD, 8, CORE, BEDROCK);
            assertEquals(tick == 81 ? Optional.of(Destination.UNDERWORLD) : Optional.empty(), result.getRequest());
            assertEquals(Math.min(tick, 81), result.getCounter());
            assertEquals(tick < 81 ? 0 : 10, result.getCooldown());
            counter = result.getCounter();
            cooldown = result.getCooldown();
        }
    }

    @Test
    public void firstDamageDisabledContactDistinguishesSpawnFromReturnToOverworld() {
        assertRequest(update(0, 0, FREE, true, true, OVERWORLD, 9, BEDROCK), 1, Destination.OVERWORLD_SPAWN);
        assertRequest(update(0, 0, FREE, true, true, OVERWORLD, 8, MANTLE), 1, Destination.OVERWORLD_SPAWN);
        assertRequest(update(0, 0, FREE, true, true, UNDERWORLD, 8, CORE), 1, Destination.OVERWORLD);
        assertRequest(update(0, 0, FREE, true, true, UNDERWORLD, 9, MANTLE), 1, Destination.OVERWORLD);
    }

    @Test
    public void underworldUsesEveryBaseSampleAndNetherAlwaysReturnsUnderground() {
        assertRequest(update(80, 0, FREE, true, false, UNDERWORLD, 8, CORE, MANTLE), 81, Destination.NETHER);
        assertRequest(update(81, 0, FREE, true, false, NETHER, 9), 82, Destination.UNDERWORLD);
        assertRequest(update(0, 0, FREE, true, true, NETHER, 8, CORE), 1, Destination.UNDERWORLD);
    }

    @Test
    public void eitherMountDirectionBlocksBothRequestAndRefresh() {
        Contact[] mounts = { collision(true, false), collision(false, true), collision(true, true) };
        for (Contact blocked : mounts) {
            assertIdle(update(80, 0, blocked, true, false, OVERWORLD, 8, BEDROCK), 80, 0);
            assertIdle(update(0, 1, blocked, true, true, UNDERWORLD, 8, MANTLE), 0, 1);
        }
    }

    @Test
    public void closedSwitchBlocksBothThresholdsUntilReopened() {
        assertIdle(update(79, 0, FREE, false, false, UNDERWORLD, 8, MANTLE), 79, 0);
        assertIdle(update(0, 0, FREE, false, true, OVERWORLD, 9, BEDROCK), 0, 0);
        PortalTransitFlow closed = update(80, 0, FREE, false, false, NETHER, 9);
        assertIdle(closed, 80, 0);
        assertRequest(
            update(closed.getCounter(), closed.getCooldown(), FREE, true, false, NETHER, 9),
            81,
            Destination.UNDERWORLD);
    }

    @Test
    public void cooldownRefreshSuppressesAnotherRequestEvenAtTheLastTick() {
        for (boolean allowNether : new boolean[] { true, false }) {
            assertIdle(update(80, 1, FREE, allowNether, false, UNDERWORLD, 8, MANTLE), 80, 10);
            assertIdle(update(1, 1, FREE, allowNether, true, OVERWORLD, 9, BEDROCK), 1, 10);
        }
    }

    @Test
    public void leavingDecaysAndReentryUsesTheTriggeringPortal() {
        assertIdle(update(3, 1, OUTSIDE, true, true, null, 0), 0, 1);
        PortalTransitFlow result = update(80, 0, OUTSIDE, true, false, null, 0);
        assertIdle(result, 76, 0);
        for (int count = 77; count <= 80; count++) {
            result = update(result.getCounter(), result.getCooldown(), FREE, true, false, OVERWORLD, 9, BEDROCK);
            assertIdle(result, count, 0);
        }
        assertRequest(
            update(result.getCounter(), result.getCooldown(), FREE, true, false, OVERWORLD, 8, BEDROCK),
            81,
            Destination.UNDERWORLD);
    }

    @Test
    public void onlyATriggerReadsTheSourceDimension() {
        assertIdle(update(79, 0, FREE, true, false, null, 8), 80, 0);
        assertIdle(update(80, 0, FREE, false, false, null, 8), 80, 0);
        assertIdle(update(80, 1, FREE, true, false, null, 8), 80, 10);
        assertIdle(update(80, 0, collision(false, true), true, false, null, 8), 80, 0);
        assertThrows(NullPointerException.class, () -> update(80, 0, FREE, true, false, null, 8));
    }

    @Test
    public void invalidPlayerStateFailsBeforeRouting() {
        assertThrows(IllegalArgumentException.class, () -> update(-1, 0, FREE, true, true, null, 8));
        assertThrows(IllegalArgumentException.class, () -> update(80, -1, FREE, true, false, null, 8));
        assertThrows(IllegalArgumentException.class, () -> update(80, 0, null, true, false, null, 8));
    }

    private static void assertIdle(PortalTransitFlow result, int counter, int cooldown) {
        assertEquals(counter, result.getCounter());
        assertEquals(cooldown, result.getCooldown());
        assertEquals(Optional.empty(), result.getRequest());
    }

    private static void assertRequest(PortalTransitFlow result, int counter, Destination expected) {
        assertEquals(counter, result.getCounter());
        assertEquals(10, result.getCooldown());
        assertEquals(Optional.of(expected), result.getRequest());
    }
}
