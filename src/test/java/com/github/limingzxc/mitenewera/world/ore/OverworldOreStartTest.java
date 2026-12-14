package com.github.limingzxc.mitenewera.world.ore;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;

import java.util.Random;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.ore.OreAttemptRules.Resource;
import com.github.limingzxc.mitenewera.world.ore.OverworldOreStart.Column;

/** F06-03 / WORLD-014, WORLD-015. One external X/Z selection precedes the entire height script. */
public class OverworldOreStartTest {

    @Test
    public void noBudgetSkipsEvenTheGate() {
        Script script = new Script(0);
        assertFalse(
            OverworldOreStart.attempt(Resource.ADAMANTIUM, script, script::column, script::height)
                .isPresent());
        assertEquals(0, script.gates);
        assertEquals(0, script.columns);
        assertEquals(0, script.used);
    }

    @Test
    public void missedGateConsumesOnlyOneBoundedDraw() {
        Script script = new Script(9);
        assertFalse(
            OverworldOreStart.attempt(Resource.GOLD, script, script::column, script::height)
                .isPresent());
        assertEquals(1, script.gates);
        assertEquals(0, script.columns);
        assertEquals(0, script.used);
    }

    @Test
    public void goldRetriesHeightWithoutRepeatingTheGateOrColumn() {
        assertStart(Resource.GOLD, 9, .8, .2, .2, .8);
    }

    @Test
    public void keepsTheSuppliedColumnEvenAtHeightZero() {
        Script script = new Script(0, 0, .5);
        OverworldOreStart start = OverworldOreStart
            .attempt(Resource.DIAMOND, script, () -> script.column(13, 1), script::height)
            .get();
        assertEquals(13, start.x);
        assertEquals(0, start.y);
        assertEquals(1, start.z);
        assertEquals(2, script.used);
    }

    @Test
    public void infestedStoneUsesTheSilverfishStoneHeightRule() {
        assertStart(Resource.INFESTED_STONE, 6, .25, .75);
    }

    @Test
    public void lapisLazuliUsesTheMeanOfTwoHeightDraws() {
        assertStart(Resource.LAPIS_LAZULI, 24, .75, .25);
    }

    @Test
    public void highBiasedResourcesKeepTheirOwnRanges() {
        assertStart(Resource.DIRT, 104, .75, .25);
        assertStart(Resource.GRAVEL, 102, .75, .25);
        assertStart(Resource.COAL, 76, .75, .25);
    }

    @Test
    public void otherLowBiasedOresKeepTheirOwnRanges() {
        assertStart(Resource.SILVER, 24, .25, .75);
        assertStart(Resource.IRON, 16, .25, .75);
        assertStart(Resource.MITHRIL, 8, .25, .75);
        assertStart(Resource.REDSTONE, 6, .25, .75);
        assertStart(Resource.DIAMOND, 8, .25, .75);
    }

    @Test
    public void copperSelectsItsHeightBranchOnlyAfterPickingTheColumn() {
        assertStart(Resource.COPPER, 51, .25, 0);
        assertStart(Resource.COPPER, 25, .5, .8, .2, .2, .8);
    }

    @Test
    public void invalidGateStopsBeforeColumnSelection() {
        Script script = new Script(10);
        assertThrows(
            IllegalArgumentException.class,
            () -> OverworldOreStart.attempt(Resource.GOLD, script, script::column, script::height));
        assertEquals(1, script.gates);
        assertEquals(0, script.columns);
        assertEquals(0, script.used);
    }

    @Test
    public void missingColumnStopsBeforeHeight() {
        Script script = new Script(0);
        assertThrows(
            NullPointerException.class,
            () -> OverworldOreStart.attempt(Resource.GOLD, script, () -> null, script::height));
        assertEquals(1, script.gates);
        assertEquals(0, script.used);
    }

    @Test
    public void invalidHeightDoesNotRestartTheAttempt() {
        Script script = new Script(0, .25, Double.NaN);
        assertThrows(
            IllegalArgumentException.class,
            () -> OverworldOreStart.attempt(Resource.GOLD, script, script::column, script::height));
        assertEquals(2, script.used);
    }

    private static void assertStart(Resource resource, int expectedY, double... heights) {
        Script script = new Script(0, heights);
        OverworldOreStart start = OverworldOreStart.attempt(resource, script, script::column, script::height)
            .get();
        assertEquals(3, start.x);
        assertEquals(resource.name(), expectedY, start.y);
        assertEquals(11, start.z);
        assertEquals(heights.length, script.used);
    }

    private static final class Script extends Random {

        private static final long serialVersionUID = 1L;
        private final int gate;
        private final double[] heights;
        private int gates;
        private int columns;
        private int used;

        private Script(int gate, double... heights) {
            this.gate = gate;
            this.heights = heights;
        }

        @Override
        public int nextInt(int bound) {
            assertEquals(10, bound);
            assertEquals(0, gates++);
            return gate;
        }

        @Override
        protected int next(int bits) {
            throw new AssertionError("Unexpected random draw");
        }

        private Column column() {
            return column(3, 11);
        }

        private Column column(int x, int z) {
            assertEquals(1, gates);
            assertEquals(0, gate);
            assertEquals(0, columns++);
            return new Column(x, z);
        }

        private double height() {
            assertEquals(1, columns);
            return heights[used++];
        }
    }
}
