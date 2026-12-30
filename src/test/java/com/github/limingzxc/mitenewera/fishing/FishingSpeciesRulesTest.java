package com.github.limingzxc.mitenewera.fishing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

import org.junit.Test;

import com.github.limingzxc.mitenewera.fishing.FishingSpeciesRules.BlockKind;
import com.github.limingzxc.mitenewera.fishing.FishingSpeciesRules.Environment;
import com.github.limingzxc.mitenewera.fishing.FishingSpeciesRules.Species;

/** G03-13 / ADV-022. Each call supplies the outcome of the initial 80% branch. */
public class FishingSpeciesRulesTest {

    private static final EnumSet<BlockKind> BLOCKERS = EnumSet.of(BlockKind.DIRT, BlockKind.GRASS, BlockKind.SAND);

    @Test
    public void directOrdinaryFishNeedsNoEnvironmentQueries() {
        assertEquals(Species.ORDINARY, FishingSpeciesRules.select(true, new NonOcean() {

            @Override
            public boolean isOcean() {
                throw new AssertionError("Unexpected biome query");
            }
        }));
    }

    @Test
    public void remainingBranchOutsideOceanGivesOrdinaryFishWithoutScanning() {
        assertEquals(Species.ORDINARY, FishingSpeciesRules.select(false, new NonOcean()));
    }

    @Test
    public void clearOceanYieldsLargeFishAndVisitsExactlyTheClosedBox() {
        Set<String> visited = new HashSet<>();
        Species result = inOcean((x, y, z) -> {
            assertTrue(x >= -16 && x <= 16 && y >= -3 && y <= 0 && z >= -16 && z <= 16);
            assertTrue(visited.add(x + "," + y + "," + z));
            return BlockKind.OTHER;
        });
        assertEquals(Species.LARGE, result);
        assertEquals(4356, visited.size());
    }

    @Test
    public void eachBlockerAloneAnywhereInsideIncludingFacesAndCornersGivesOrdinaryFish() {
        for (BlockKind blocker : BLOCKERS) {
            for (int x = -16; x <= 16; x++) {
                for (int y = -3; y <= 0; y++) {
                    for (int z = -16; z <= 16; z++) {
                        assertSingleBlock(Species.ORDINARY, blocker, x, y, z);
                    }
                }
            }
        }
    }

    @Test
    public void eachBlockerOneCellBeyondAnyFaceStillAllowsLargeFish() {
        for (BlockKind blocker : BLOCKERS) {
            assertSingleBlock(Species.LARGE, blocker, -17, -1, 0);
            assertSingleBlock(Species.LARGE, blocker, 17, -1, 0);
            assertSingleBlock(Species.LARGE, blocker, 0, -1, -17);
            assertSingleBlock(Species.LARGE, blocker, 0, -1, 17);
            assertSingleBlock(Species.LARGE, blocker, 0, -4, 0);
            assertSingleBlock(Species.LARGE, blocker, 0, 1, 0);
        }
    }

    private static void assertSingleBlock(Species expected, BlockKind kind, int x, int y, int z) {
        Species result = inOcean((dx, dy, dz) -> dx == x && dy == y && dz == z ? kind : BlockKind.OTHER);
        assertEquals(kind + " at " + x + "," + y + "," + z, expected, result);
    }

    private static Species inOcean(Ocean ocean) {
        return FishingSpeciesRules.select(false, ocean);
    }

    private interface Ocean extends Environment {

        @Override
        default boolean isOcean() {
            return true;
        }
    }

    private static class NonOcean implements Environment {

        @Override
        public boolean isOcean() {
            return false;
        }

        @Override
        public BlockKind blockAt(int dx, int dy, int dz) {
            throw new AssertionError("Unexpected block query");
        }
    }
}
