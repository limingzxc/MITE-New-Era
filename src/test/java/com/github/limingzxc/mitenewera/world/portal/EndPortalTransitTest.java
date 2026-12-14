package com.github.limingzxc.mitenewera.world.portal;

import static com.github.limingzxc.mitenewera.world.portal.EndPortalTransit.REQUEST_DRAGON_HEAL;
import static com.github.limingzxc.mitenewera.world.portal.EndPortalTransit.Traveler.FIRST_TIME_PLAYER;
import static com.github.limingzxc.mitenewera.world.portal.EndPortalTransit.Traveler.NON_PLAYER;
import static com.github.limingzxc.mitenewera.world.portal.EndPortalTransit.Traveler.RETURNING_PLAYER;
import static com.github.limingzxc.mitenewera.world.portal.EndPortalTransit.collision;
import static org.junit.Assert.assertEquals;

import java.util.OptionalInt;

import org.junit.Test;

public class EndPortalTransitTest {

    @Test
    public void e1NonPlayerRequestsDimensionOneOnFirstContact() {
        assertRequest(EndPortalTransit.TRAVEL, collision(true, false, false, 0, NON_PLAYER, false));
    }

    @Test
    public void e2ClientCannotRequestTravel() {
        assertBlocked(collision(false, false, false, 0, NON_PLAYER, false));
    }

    @Test
    public void e2RidingBlocksTravel() {
        assertBlocked(collision(true, true, false, 0, RETURNING_PLAYER, false));
    }

    @Test
    public void e2BeingRiddenBlocksTravel() {
        assertBlocked(collision(true, false, true, 0, NON_PLAYER, false));
    }

    @Test
    public void e2BothMountDirectionsBlockTravel() {
        assertBlocked(collision(true, true, true, 1, RETURNING_PLAYER, false));
    }

    @Test
    public void e2ClientAndMountsSuppressBothPlayerRequests() {
        for (int source : new int[] { 0, 1 }) {
            assertBlocked(collision(false, false, false, source, FIRST_TIME_PLAYER, false));
            assertBlocked(collision(true, true, false, source, FIRST_TIME_PLAYER, false));
            assertBlocked(collision(true, false, true, source, FIRST_TIME_PLAYER, false));
        }
    }

    @Test
    public void e3PlayerInEndRequestsVictoryExitWithDimensionOneAsTarget() {
        assertRequest(EndPortalTransit.LEAVE_END, collision(true, false, false, 1, RETURNING_PLAYER, false));
        assertRequest(EndPortalTransit.LEAVE_END, collision(true, false, false, 1, RETURNING_PLAYER, true));
    }

    @Test
    public void e3ExitTakesPrecedenceOverFirstEntryFacts() {
        assertRequest(EndPortalTransit.LEAVE_END, collision(true, false, false, 1, FIRST_TIME_PLAYER, false));
    }

    @Test
    public void e3NonPlayerInEndHasNoVictoryExit() {
        assertRequest(EndPortalTransit.TRAVEL, collision(true, false, false, 1, NON_PLAYER, false));
    }

    @Test
    public void e4FirstPlayerEnteringEmptyEndRequestsDragonHealing() {
        assertRequest(REQUEST_DRAGON_HEAL, collision(true, false, false, 0, FIRST_TIME_PLAYER, false));
        assertRequest(REQUEST_DRAGON_HEAL, collision(true, false, false, -1, FIRST_TIME_PLAYER, false));
    }

    @Test
    public void e4OtherPlayersPreventHealingOnFirstEntry() {
        assertRequest(EndPortalTransit.TRAVEL, collision(true, false, false, 0, FIRST_TIME_PLAYER, true));
    }

    @Test
    public void e4ReturningPlayerNeverRequestsHealing() {
        assertRequest(EndPortalTransit.TRAVEL, collision(true, false, false, 0, RETURNING_PLAYER, false));
        assertRequest(EndPortalTransit.TRAVEL, collision(true, false, false, 0, RETURNING_PLAYER, true));
    }

    @Test(expected = NullPointerException.class)
    public void e5MissingTravelerCannotBeTreatedAsAPlayer() {
        collision(true, false, false, 1, null, false);
    }

    private static void assertBlocked(EndPortalTransit result) {
        assertEquals(EndPortalTransit.BLOCKED, result);
        assertEquals(OptionalInt.empty(), result.targetDimension());
    }

    private static void assertRequest(EndPortalTransit expected, EndPortalTransit result) {
        assertEquals(expected, result);
        assertEquals(OptionalInt.of(1), result.targetDimension());
    }
}
