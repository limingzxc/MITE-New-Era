package com.github.limingzxc.mitenewera.fishing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

import com.github.limingzxc.mitenewera.fishing.FishingSpeciesRules.BlockKind;
import com.github.limingzxc.mitenewera.fishing.FishingSpeciesRules.Environment;
import com.github.limingzxc.mitenewera.fishing.FishingSpeciesRules.Species;

/** G03-26 / ADV-022. Exhaust the provisional 100 equally likely samples for one catch. */
public class FishingSpeciesSamplerTest {

    @Test
    public void directSamplesSkipTheEnvironment() {
        for (int sample = 0; sample < 80; sample++) {
            Water water = new Water(true);
            assertEquals("sample " + sample, Species.ORDINARY, FishingSpeciesSampler.sample(sample, water));
            assertEquals(0, water.biomeReads);
            assertEquals(0, water.blockReads);
        }
    }

    @Test
    public void remainingSamplesGiveLargeFishInClearOcean() {
        for (int sample = 80; sample < 100; sample++) {
            Water water = new Water(true);
            assertEquals("sample " + sample, Species.LARGE, FishingSpeciesSampler.sample(sample, water));
            assertEquals(1, water.biomeReads);
            assertEquals(4356, water.blockReads);
        }
    }

    @Test
    public void remainingSamplesSkipBlocksOutsideOcean() {
        for (int sample = 80; sample < 100; sample++) {
            Water water = new Water(false);
            assertEquals("sample " + sample, Species.ORDINARY, FishingSpeciesSampler.sample(sample, water));
            assertEquals(1, water.biomeReads);
            assertEquals(0, water.blockReads);
        }
    }

    @Test
    public void shoreOrShallowBottomPreventsLargeFish() {
        for (int sample = 80; sample < 100; sample++) {
            for (BlockKind kind : new BlockKind[] { BlockKind.DIRT, BlockKind.GRASS, BlockKind.SAND }) {
                assertBlocked(sample, kind, 16, 0, -16);
                assertBlocked(sample, kind, 0, -3, 0);
            }
        }
    }

    private static void assertBlocked(int sample, BlockKind kind, int x, int y, int z) {
        Water water = new Water(true) {

            @Override
            public BlockKind blockAt(int dx, int dy, int dz) {
                return dx == x && dy == y && dz == z ? kind : BlockKind.OTHER;
            }
        };
        assertEquals(kind + " at sample " + sample, Species.ORDINARY, FishingSpeciesSampler.sample(sample, water));
        assertEquals(1, water.biomeReads);
    }

    @Test
    public void invalidSamplesFailBeforeEnvironmentQueries() {
        for (int sample : new int[] { Integer.MIN_VALUE, -1, 100, Integer.MAX_VALUE }) {
            Water water = new Water(true);
            assertThrows(IllegalArgumentException.class, () -> FishingSpeciesSampler.sample(sample, water));
            assertEquals(0, water.biomeReads);
            assertEquals(0, water.blockReads);
        }
    }

    private static class Water implements Environment {

        private final boolean ocean;
        private int biomeReads;
        private int blockReads;

        private Water(boolean ocean) {
            this.ocean = ocean;
        }

        @Override
        public boolean isOcean() {
            biomeReads++;
            return ocean;
        }

        @Override
        public BlockKind blockAt(int dx, int dy, int dz) {
            blockReads++;
            return BlockKind.OTHER;
        }
    }
}
