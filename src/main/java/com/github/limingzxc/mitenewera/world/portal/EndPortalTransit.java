package com.github.limingzxc.mitenewera.world.portal;

import java.util.Objects;
import java.util.OptionalInt;

/** G04-11 / ADV-012. Requests from one collision with an existing End portal. */
public enum EndPortalTransit {

    BLOCKED,
    TRAVEL,
    REQUEST_DRAGON_HEAL,
    LEAVE_END;

    private static final int END = 1;

    /** The caller supplies first-entry history independently of current End occupancy. */
    public enum Traveler {
        NON_PLAYER,
        FIRST_TIME_PLAYER,
        RETURNING_PLAYER
    }

    /** Only other players already in the End count towards occupancy. */
    public static EndPortalTransit collision(boolean serverSide, boolean riding, boolean ridden, int sourceDimension,
        Traveler traveler, boolean otherPlayersInEnd) {
        if (!serverSide || riding || ridden) {
            return BLOCKED;
        }
        Objects.requireNonNull(traveler, "traveler");
        if (sourceDimension == END && traveler != Traveler.NON_PLAYER) {
            return LEAVE_END;
        }
        if (traveler == Traveler.FIRST_TIME_PLAYER && !otherPlayersInEnd) {
            return REQUEST_DRAGON_HEAL;
        }
        return TRAVEL;
    }

    /** Every eligible collision requests dimension 1, including the player's victory exit. */
    public OptionalInt targetDimension() {
        return this == BLOCKED ? OptionalInt.empty() : OptionalInt.of(END);
    }
}
