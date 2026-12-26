package com.github.limingzxc.mitenewera.world.time;

import static com.github.limingzxc.mitenewera.world.time.DimensionAgeRules.Connections.GHOSTS_ONLY;
import static com.github.limingzxc.mitenewera.world.time.DimensionAgeRules.Connections.HAS_NON_GHOST;
import static com.github.limingzxc.mitenewera.world.time.DimensionAgeRules.Connections.NONE;
import static com.github.limingzxc.mitenewera.world.time.DimensionAgeRules.Dimension.END;
import static com.github.limingzxc.mitenewera.world.time.DimensionAgeRules.Dimension.NETHER;
import static com.github.limingzxc.mitenewera.world.time.DimensionAgeRules.Dimension.OVERWORLD;
import static com.github.limingzxc.mitenewera.world.time.DimensionAgeRules.Dimension.UNDERWORLD;
import static com.github.limingzxc.mitenewera.world.time.DimensionAgeRules.Gate.ALLOW;
import static com.github.limingzxc.mitenewera.world.time.DimensionAgeRules.Gate.DENY;
import static com.github.limingzxc.mitenewera.world.time.DimensionAgeRules.Gate.UNRESOLVED;
import static com.github.limingzxc.mitenewera.world.time.DimensionAgeRules.Mode.DEDICATED;
import static com.github.limingzxc.mitenewera.world.time.DimensionAgeRules.Mode.SINGLE_PLAYER;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.util.Collections;
import java.util.EnumSet;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.time.DimensionAgeRules.Connections;
import com.github.limingzxc.mitenewera.world.time.DimensionAgeRules.Decision;
import com.github.limingzxc.mitenewera.world.time.DimensionAgeRules.Dimension;
import com.github.limingzxc.mitenewera.world.time.DimensionAgeRules.Gate;
import com.github.limingzxc.mitenewera.world.time.DimensionAgeRules.Mode;

public class DimensionAgeRulesTest {

    @Test
    public void dedicatedOverworldAlwaysAgesButRandomTicksRequireANonGhostConnection() {
        check(ALLOW, DENY, DEDICATED, OVERWORLD, false, NONE);
        check(ALLOW, DENY, DEDICATED, OVERWORLD, true, GHOSTS_ONLY);
        check(ALLOW, ALLOW, DEDICATED, OVERWORLD, false, HAS_NON_GHOST, END);
    }

    @Test
    public void dedicatedNetherAndUnderworldRequireTheirOwnHistoryAndAnyOfThreeDimensions() {
        for (Dimension target : new Dimension[] { NETHER, UNDERWORLD }) {
            for (Dimension location : new Dimension[] { OVERWORLD, NETHER, UNDERWORLD }) {
                check(DENY, DENY, DEDICATED, target, false, HAS_NON_GHOST, location);
                check(ALLOW, ALLOW, DEDICATED, target, true, HAS_NON_GHOST, location);
            }
            check(DENY, DENY, DEDICATED, target, true, NONE);
            check(DENY, DENY, DEDICATED, target, true, GHOSTS_ONLY);
            check(DENY, DENY, DEDICATED, target, true, HAS_NON_GHOST, END);
            check(ALLOW, ALLOW, DEDICATED, target, true, HAS_NON_GHOST, END, OVERWORLD);
        }
    }

    @Test
    public void dedicatedEndRequiresLocalPresenceRegardlessOfHistory() {
        for (boolean visited : new boolean[] { false, true }) {
            check(DENY, DENY, DEDICATED, END, visited, HAS_NON_GHOST, OVERWORLD, UNDERWORLD, NETHER);
            check(ALLOW, ALLOW, DEDICATED, END, visited, HAS_NON_GHOST, END);
        }
    }

    @Test
    public void singlePlayerOverworldDistinguishesNoConnectionFromGhostsAndEndOnly() {
        check(ALLOW, DENY, SINGLE_PLAYER, OVERWORLD, false, NONE);
        check(DENY, DENY, SINGLE_PLAYER, OVERWORLD, true, HAS_NON_GHOST, END);
        check(DENY, DENY, SINGLE_PLAYER, OVERWORLD, true, HAS_NON_GHOST);
        for (Dimension location : new Dimension[] { OVERWORLD, NETHER, UNDERWORLD }) {
            check(ALLOW, ALLOW, SINGLE_PLAYER, OVERWORLD, false, HAS_NON_GHOST, location);
        }
    }

    @Test
    public void singlePlayerGhostOnlyConnectionsHoldEveryDimension() {
        for (Dimension target : Dimension.values()) {
            check(DENY, DENY, SINGLE_PLAYER, target, true, GHOSTS_ONLY);
        }
    }

    @Test
    public void unknownSinglePlayerBranchesDoNotInheritDedicatedPolicy() {
        for (Dimension target : new Dimension[] { NETHER, UNDERWORLD, END }) {
            check(UNRESOLVED, DENY, SINGLE_PLAYER, target, false, NONE);
            check(UNRESOLVED, UNRESOLVED, SINGLE_PLAYER, target, true, HAS_NON_GHOST, target);
        }
    }

    @Test
    public void missingFactsAreNotTreatedAsAnEmptyServer() {
        EnumSet<Dimension> empty = EnumSet.noneOf(Dimension.class);
        assertThrows(IllegalArgumentException.class, () -> DimensionAgeRules.evaluate(null, END, true, NONE, empty));
        assertThrows(
            IllegalArgumentException.class,
            () -> DimensionAgeRules.evaluate(DEDICATED, null, true, NONE, empty));
        assertThrows(
            IllegalArgumentException.class,
            () -> DimensionAgeRules.evaluate(DEDICATED, END, true, null, empty));
        assertThrows(
            IllegalArgumentException.class,
            () -> DimensionAgeRules.evaluate(DEDICATED, END, true, NONE, null));
    }

    private static void check(Gate age, Gate random, Mode mode, Dimension target, boolean visited,
        Connections connections, Dimension... occupied) {
        EnumSet<Dimension> players = EnumSet.noneOf(Dimension.class);
        Collections.addAll(players, occupied);
        Decision result = DimensionAgeRules.evaluate(mode, target, visited, connections, players);
        assertEquals(age, result.getAgeAdvance());
        assertEquals(random, result.getNormalRandomTicks());
    }
}
