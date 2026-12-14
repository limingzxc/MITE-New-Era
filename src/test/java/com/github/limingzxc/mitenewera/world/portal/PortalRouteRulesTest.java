package com.github.limingzxc.mitenewera.world.portal;

import static com.github.limingzxc.mitenewera.world.portal.PortalRouteRules.Dimension.NETHER;
import static com.github.limingzxc.mitenewera.world.portal.PortalRouteRules.Dimension.OVERWORLD;
import static com.github.limingzxc.mitenewera.world.portal.PortalRouteRules.Dimension.UNDERWORLD;
import static com.github.limingzxc.mitenewera.world.portal.PortalRouteRules.destinationMarker;
import static com.github.limingzxc.mitenewera.world.portal.PortalRouteRules.touchesBottom;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.portal.PortalRouteRules.BaseCell;
import com.github.limingzxc.mitenewera.world.portal.PortalRouteRules.BlockKind;

/** G04-04 vectors for ADV-008 and ADV-009, with portal markers asserted independently of the implementation. */
public class PortalRouteRulesTest {

    private static final BaseCell BEDROCK = new BaseCell(BlockKind.BEDROCK, 0);
    private static final BaseCell MANTLE_ZERO = new BaseCell(BlockKind.MANTLE_OR_CORE, 0);
    private static final BaseCell MANTLE_ONE = new BaseCell(BlockKind.MANTLE_OR_CORE, 1);
    private static final BaseCell OTHER = new BaseCell(BlockKind.OTHER, 0);

    @Test
    public void runeGateKeepsTheSourceMarkerEvenWhenTheBaseMatches() {
        assertEquals(8, destinationMarker(OVERWORLD, true, 8, BEDROCK));
        assertEquals(9, destinationMarker(UNDERWORLD, true, 8, MANTLE_ZERO));
        assertEquals(10, destinationMarker(NETHER, true, 8, MANTLE_ONE));
    }

    @Test
    public void runeGateDoesNotRequireBottomContact() {
        assertEquals(8, destinationMarker(OVERWORLD, true, 9, OTHER));
        assertEquals(9, destinationMarker(UNDERWORLD, true, 9, OTHER));
        assertEquals(10, destinationMarker(NETHER, true, 9, OTHER));
    }

    @Test
    public void ordinaryOverworldGateOnlyLeadsUndergroundOnBottomContact() {
        assertEquals(1, destinationMarker(OVERWORLD, false, 8, OTHER, BEDROCK));
        assertEquals(0, destinationMarker(OVERWORLD, false, 8, MANTLE_ZERO));
        assertEquals(0, destinationMarker(OVERWORLD, false, 9, BEDROCK));
    }

    @Test
    public void ordinaryUnderworldGateOnlyLeadsToTheNetherOnBottomContact() {
        assertEquals(2, destinationMarker(UNDERWORLD, false, 8, MANTLE_ZERO));
        assertEquals(0, destinationMarker(UNDERWORLD, false, 8, MANTLE_ONE));
        assertEquals(0, destinationMarker(UNDERWORLD, false, 9, MANTLE_ZERO));
    }

    @Test
    public void ordinaryNetherGateAlwaysLeadsToTheUnderworld() {
        assertEquals(1, destinationMarker(NETHER, false, 8, MANTLE_ONE));
        assertEquals(1, destinationMarker(NETHER, false, 8, MANTLE_ZERO));
        assertEquals(1, destinationMarker(NETHER, false, 9, OTHER));
    }

    @Test
    public void heightLimitIncludesEightAndUsesTheLowestFrameY() {
        assertTrue(touchesBottom(OVERWORLD, 7, BEDROCK));
        assertTrue(touchesBottom(OVERWORLD, 8, BEDROCK));
        assertFalse(touchesBottom(OVERWORLD, 9, BEDROCK));
    }

    @Test
    public void anySingleMatchingCellDirectlyBelowTheFrameIsEnough() {
        assertFalse(touchesBottom(UNDERWORLD, 8));
        assertFalse(touchesBottom(UNDERWORLD, 8, OTHER, BEDROCK, MANTLE_ONE));
        assertTrue(touchesBottom(UNDERWORLD, 8, MANTLE_ZERO, OTHER, MANTLE_ONE));
        assertTrue(touchesBottom(UNDERWORLD, 8, OTHER, MANTLE_ZERO, BEDROCK));
        assertTrue(touchesBottom(UNDERWORLD, 8, OTHER, MANTLE_ONE, MANTLE_ZERO));
    }

    @Test
    public void overworldRequiresBedrockAndIgnoresItsMetadata() {
        assertTrue(touchesBottom(OVERWORLD, 8, BEDROCK));
        assertTrue(touchesBottom(OVERWORLD, 8, new BaseCell(BlockKind.BEDROCK, 15)));
        assertFalse(touchesBottom(OVERWORLD, 8, OTHER, MANTLE_ZERO, MANTLE_ONE));
    }

    @Test
    public void underworldRequiresMantleOrCoreWithMetadataZero() {
        assertTrue(touchesBottom(UNDERWORLD, 8, MANTLE_ZERO));
        assertFalse(touchesBottom(UNDERWORLD, 8, BEDROCK, OTHER, MANTLE_ONE));
        assertFalse(touchesBottom(UNDERWORLD, 8, new BaseCell(BlockKind.MANTLE_OR_CORE, 2)));
    }

    @Test
    public void netherRequiresMantleOrCoreWithMetadataOneDespiteItsFixedOrdinaryRoute() {
        assertTrue(touchesBottom(NETHER, 8, MANTLE_ONE));
        assertFalse(touchesBottom(NETHER, 9, MANTLE_ONE));
        assertFalse(touchesBottom(NETHER, 8, MANTLE_ZERO, new BaseCell(BlockKind.BEDROCK, 1)));
        assertFalse(touchesBottom(NETHER, 8, new BaseCell(BlockKind.OTHER, 1)));
        assertFalse(touchesBottom(NETHER, 8, new BaseCell(BlockKind.MANTLE_OR_CORE, 3)));
    }
}
