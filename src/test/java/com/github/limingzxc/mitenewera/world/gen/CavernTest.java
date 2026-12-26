package com.github.limingzxc.mitenewera.world.gen;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Random;

import org.junit.Test;

public class CavernTest {

    private static final CavernSites.Land LAND = (x, z) -> true;

    @Test
    public void legacySiteStillNeedsLandAndCoversExactlyFourByFour() {
        CavernSites sites = new CavernSites(1L, LAND);
        CavernSites.Site site = sites.origin(-14, 29);
        assertEquals(2375913967323326907L, site.seed);
        Random random = new Random(site.seed);
        random.nextInt(200);
        random.nextInt(2);
        assertEquals(2617667064333438329L, random.nextLong());
        assertTrue(site.legacy && site.mycelium);
        assertFalse(site.water || site.lava);
        for (int x = -14; x <= -11; x++) {
            for (int z = 29; z <= 32; z++) {
                assertEquals(site.seed, sites.covering(x, z).seed);
            }
        }
        assertNull(sites.covering(-10, 32));
        assertNull(sites.covering(-14, 28));
        assertNull(new CavernSites(1L, (x, z) -> false).origin(-14, 29));
        assertNull(new CavernSites(2L, LAND).origin(-14, 29));
    }

    @Test
    public void checksOnlyTheForwardSquareAndRejectsNearbyRandomHits() {
        CavernSites sites = new CavernSites(1L, LAND);
        // All three coordinates pass the MapGenBase-seeded 1 in 200 draw.
        assertNull(sites.origin(1, 34));
        assertNull(sites.origin(8, 212));
        assertNotNull(sites.origin(11, 213));
        assertNotNull(sites.origin(64, 49));
        assertNull(new CavernSites(1L, (x, z) -> x != 67 || z != 52).origin(64, 49));
        assertNotNull(new CavernSites(1L, (x, z) -> x != 64 || z != 52).origin(64, 49));
        assertNotNull(new CavernSites(1L, (x, z) -> x != 63 || z != 48).origin(64, 49));
    }

    @Test
    public void fungalSitesForbidBothLiquidsAndOrdinaryPermissionsAreIndependent() {
        CavernSites sites = new CavernSites(1L, LAND);
        CavernSites.Site fungal = sites.origin(19, 239);
        assertTrue(fungal.mycelium);
        assertFalse(fungal.water || fungal.lava || fungal.legacy);
        CavernSites.Site wet = sites.origin(64, 59);
        CavernSites.Site hot = sites.origin(66, 90);
        assertTrue(wet.water && !wet.lava);
        assertTrue(!hot.water && hot.lava);
    }

    @Test
    public void smoothingUsesTheOldSnapshotIncludingCenterAndKeepsTheBoundary() {
        Random random = new Random(23L);
        byte[] cells = new byte[64 * 48 * 64];
        for (int i = 0; i < cells.length; i++) cells[i] = (byte) random.nextInt(2);
        byte[] old = cells.clone();
        CavernShape.smooth(cells, new byte[cells.length], 1);
        for (int i = 0; i < cells.length; i++) {
            int x = i % 64;
            int y = i / 4096;
            int z = i / 64 % 64;
            if (x == 0 || y == 0 || z == 0 || x == 63 || y == 47 || z == 63) {
                assertEquals(old[i], cells[i]);
                continue;
            }
            int walls = 0;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) walls += old[i + dx + dy * 4096 + dz * 64];
                }
            }
            assertEquals(walls < 14 ? 0 : 1, cells[i]);
        }
    }

    @Test
    public void coldRebuildPreservesBothSidesOfTheSeamsAndGlobalFloor() {
        CavernShape a = CavernShape.create(2375913967323326907L, true, true);
        CavernShape b = CavernShape.create(2375913967323326907L, true, true);
        int lowest = 48;
        int crossesX = 0;
        int crossesZ = 0;
        for (int y = 47; y >= 0; y--) {
            for (int x = 0; x < 64; x++) {
                for (int z = 0; z < 64; z++) {
                    assertEquals(a.air(x, y, z), b.air(x, y, z));
                    if (!a.air(x, y, z)) continue;
                    lowest = y;
                    if (x == 31 && b.air(x + 1, y, z)) crossesX++;
                    if (z == 31 && b.air(x, y, z + 1)) crossesZ++;
                }
            }
        }
        assertTrue(lowest > 0 && lowest < 47);
        assertEquals(lowest, a.lowest);
        assertTrue(crossesX > 0 && crossesZ > 0);
    }
}
