package com.github.limingzxc.mitenewera.world.portal;

import static com.github.limingzxc.mitenewera.world.portal.ObsidianFrameRules.Cell.AIR;
import static com.github.limingzxc.mitenewera.world.portal.ObsidianFrameRules.Cell.FIRE;
import static com.github.limingzxc.mitenewera.world.portal.ObsidianFrameRules.Cell.OBSIDIAN;
import static com.github.limingzxc.mitenewera.world.portal.ObsidianFrameRules.Cell.SPARK;
import static com.github.limingzxc.mitenewera.world.portal.PortalRouteFlow.evaluate;
import static com.github.limingzxc.mitenewera.world.portal.PortalRouteRules.Dimension.NETHER;
import static com.github.limingzxc.mitenewera.world.portal.PortalRouteRules.Dimension.OVERWORLD;
import static com.github.limingzxc.mitenewera.world.portal.PortalRouteRules.Dimension.UNDERWORLD;
import static com.github.limingzxc.mitenewera.world.portal.RuneAddressRules.Material.ADAMANTIUM_RUNE;
import static com.github.limingzxc.mitenewera.world.portal.RuneAddressRules.Material.MITHRIL_RUNE;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.util.Optional;
import java.util.OptionalInt;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.portal.ObsidianFrameRules.Cell;
import com.github.limingzxc.mitenewera.world.portal.PortalRouteFlow.Route;
import com.github.limingzxc.mitenewera.world.portal.PortalRouteRules.BaseCell;
import com.github.limingzxc.mitenewera.world.portal.PortalRouteRules.BlockKind;
import com.github.limingzxc.mitenewera.world.portal.RuneAddressRules.Corner;
import com.github.limingzxc.mitenewera.world.portal.RuneAddressRules.Material;

/** G04-12 / ADV-008, ADV-009, ADV-011. Each call starts with an unclassified frame. */
public class PortalRouteFlowTest {

    private static final Corner PLAIN = new Corner(Material.OTHER, 0);
    private static final Corner MITHRIL = new Corner(MITHRIL_RUNE, 0);
    private static final Corner ADAMANTIUM = new Corner(ADAMANTIUM_RUNE, 0);
    private static final BaseCell BEDROCK = new BaseCell(BlockKind.BEDROCK, 0);
    private static final BaseCell MANTLE = new BaseCell(BlockKind.MANTLE_OR_CORE, 0);
    private static final BaseCell CORE = new BaseCell(BlockKind.MANTLE_OR_CORE, 1);

    private static Cell[][] frame() {
        return new Cell[][] { { null, OBSIDIAN, OBSIDIAN, null }, { OBSIDIAN, AIR, FIRE, OBSIDIAN },
            { OBSIDIAN, SPARK, AIR, OBSIDIAN }, { OBSIDIAN, AIR, AIR, OBSIDIAN }, { null, OBSIDIAN, OBSIDIAN, null } };
    }

    @Test
    public void brokenFrameSkipsBothCornerAndRouteChecks() {
        Cell[][] plane = frame();
        plane[0][1] = AIR;
        assertEquals(Optional.empty(), evaluate(false, plane, null, PLAIN, PLAIN, PLAIN, OVERWORLD, 8));
        assertEquals(Optional.empty(), evaluate(false, plane, PLAIN, PLAIN, PLAIN, PLAIN, null, 8));

        plane[0][1] = OBSIDIAN;
        assertThrows(IllegalArgumentException.class, () -> evaluate(false, plane, null, PLAIN, PLAIN, PLAIN, null, 8));
    }

    @Test
    public void blockedOpeningAndEndRejectOtherwiseRoutableFrames() {
        Cell[][] plane = frame();
        Corner rune = MITHRIL;
        assertEquals(Optional.empty(), evaluate(true, plane, rune, rune, rune, rune, null, 8));
        plane[2][1] = OBSIDIAN;
        assertEquals(Optional.empty(), evaluate(false, plane, rune, rune, rune, rune, UNDERWORLD, 8, MANTLE));
    }

    @Test
    public void ordinaryFramesUseTheSourceHeightAndAllBaseSamples() {
        Cell[][] plane = frame();
        BaseCell[] below = { CORE, BEDROCK };
        assertRoute(1, OptionalInt.empty(), evaluate(false, plane, PLAIN, PLAIN, PLAIN, PLAIN, OVERWORLD, 8, below));
        assertRoute(0, OptionalInt.empty(), evaluate(false, plane, PLAIN, PLAIN, PLAIN, PLAIN, OVERWORLD, 9, BEDROCK));
        assertRoute(2, OptionalInt.empty(), evaluate(false, plane, PLAIN, PLAIN, PLAIN, PLAIN, UNDERWORLD, 8, MANTLE));
        assertRoute(0, OptionalInt.empty(), evaluate(false, plane, PLAIN, PLAIN, PLAIN, PLAIN, UNDERWORLD, 8, CORE));
        assertRoute(1, OptionalInt.empty(), evaluate(false, plane, PLAIN, PLAIN, PLAIN, PLAIN, NETHER, 9));
    }

    @Test
    public void zeroAddressOverridesOrdinaryRoutesForBothRuneMaterials() {
        for (Corner rune : new Corner[] { MITHRIL, ADAMANTIUM }) {
            assertRoute(8, OptionalInt.of(0), evaluate(false, frame(), rune, rune, rune, rune, OVERWORLD, 8, BEDROCK));
            assertRoute(9, OptionalInt.of(0), evaluate(false, frame(), rune, rune, rune, rune, UNDERWORLD, 8, MANTLE));
            assertRoute(10, OptionalInt.of(0), evaluate(false, frame(), rune, rune, rune, rune, NETHER, 9));
        }
    }

    @Test
    public void addressFollowsExternalOrderOnTheSamePlane() {
        Cell[][] plane = frame();
        Corner a = new Corner(ADAMANTIUM_RUNE, 1);
        Corner b = new Corner(ADAMANTIUM_RUNE, 2);
        Corner c = new Corner(ADAMANTIUM_RUNE, 3);
        Corner d = new Corner(ADAMANTIUM_RUNE, 4);
        assertRoute(9, OptionalInt.of(0x4321), evaluate(false, plane, a, b, c, d, UNDERWORLD, 8, MANTLE));
        assertRoute(9, OptionalInt.of(0x1234), evaluate(false, plane, d, c, b, a, UNDERWORLD, 8, MANTLE));
    }

    @Test
    public void changingOneCornerFallsBackToOrdinaryRoutingWithoutMutatingInputsOrPriorResult() {
        Cell[][] plane = frame();
        BaseCell[] below = { CORE, MANTLE };
        Corner rune = MITHRIL;
        Optional<Route> first = evaluate(false, plane, rune, rune, rune, rune, UNDERWORLD, 8, below);
        assertRoute(2, OptionalInt.empty(), evaluate(false, plane, rune, rune, ADAMANTIUM, rune, UNDERWORLD, 8, below));
        assertRoute(2, OptionalInt.empty(), evaluate(false, plane, rune, rune, PLAIN, rune, UNDERWORLD, 8, below));
        assertRoute(9, OptionalInt.of(0), first);
        assertArrayEquals(frame(), plane);
        assertArrayEquals(new BaseCell[] { CORE, MANTLE }, below);
    }

    private static void assertRoute(int marker, OptionalInt address, Optional<Route> result) {
        Route route = result.orElseThrow(() -> new AssertionError("Expected an eligible frame"));
        assertEquals(marker, route.getDestinationMarker());
        assertEquals(address, route.getRuneAddress());
    }
}
