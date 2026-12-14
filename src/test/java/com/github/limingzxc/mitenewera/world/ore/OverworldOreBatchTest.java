package com.github.limingzxc.mitenewera.world.ore;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.Random;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.ore.OreAttemptRules.Resource;
import com.github.limingzxc.mitenewera.world.ore.OverworldOreStart.Column;

/** F06-04 / WORLD-014, WORLD-015. G = gate, C = supplied column, H = one height draw. */
public class OverworldOreBatchTest {

    @Test
    public void noOverworldBudgetConsumesNothing() {
        assertMisses(Resource.ADAMANTIUM, 0);
    }

    @Test
    public void allMissesConsumeExactlyTheListedBudgets() {
        assertMisses(Resource.DIRT, 200);
        assertMisses(Resource.GRAVEL, 200);
        assertMisses(Resource.COAL, 50);
        assertMisses(Resource.COPPER, 40);
        assertMisses(Resource.SILVER, 10);
        assertMisses(Resource.GOLD, 20);
        assertMisses(Resource.IRON, 60);
        assertMisses(Resource.MITHRIL, 10);
        assertMisses(Resource.INFESTED_STONE, 5);
        assertMisses(Resource.REDSTONE, 10);
        assertMisses(Resource.DIAMOND, 5);
        assertMisses(Resource.LAPIS_LAZULI, 5);
    }

    @Test
    public void firstAndLastHitsFinishTheirHeightsBeforeTheNextGate() {
        Script script = new Script(0, 9, 3, 8, 0);
        Column[] columns = { new Column(13, 1), new Column(3, 11) };
        List<OverworldOreStart> starts = script.run(Resource.DIAMOND, columns, .8, .2, .5, .75, 0, .5);

        assertEquals("GCHHHHGGGGCHH", script.trace.toString());
        assertEquals(2, starts.size());
        assertStart(starts.get(0), 13, 16, 1);
        assertStart(starts.get(1), 3, 0, 11);
    }

    @Test
    public void consecutiveHitsRetainDuplicateStartsInAttemptOrder() {
        Script script = new Script(0, 0, 0, 0, 0);
        Column column = new Column(2, 7);
        Column[] columns = { column, column, column, column, column };
        List<OverworldOreStart> starts = script
            .run(Resource.LAPIS_LAZULI, columns, .25, .75, .25, .75, .125, .375, .75, .75, 0, 0);

        assertEquals("GCHHGCHHGCHHGCHHGCHH", script.trace.toString());
        assertEquals(5, starts.size());
        assertStart(starts.get(0), 2, 24, 7);
        assertStart(starts.get(1), 2, 24, 7);
        assertStart(starts.get(2), 2, 16, 7);
        assertStart(starts.get(3), 2, 32, 7);
        assertStart(starts.get(4), 2, 8, 7);
    }

    @Test
    public void failedHeightStopsBeforeAnotherAttempt() {
        Script script = new Script(1, 0, 0, 9, 9);
        Column[] columns = { new Column(3, 11) };
        assertThrows(IllegalArgumentException.class, () -> script.run(Resource.DIAMOND, columns, .2, Double.NaN));
        assertEquals("GGCHH", script.trace.toString());
    }

    private static void assertMisses(Resource resource, int budget) {
        int[] gates = new int[budget];
        Arrays.fill(gates, 9);
        Script script = new Script(gates);
        assertTrue(
            resource.name(),
            script.run(resource, new Column[0])
                .isEmpty());
        assertEquals(resource.name(), budget, script.trace.length());
    }

    private static void assertStart(OverworldOreStart start, int x, int y, int z) {
        assertEquals(x, start.x);
        assertEquals(y, start.y);
        assertEquals(z, start.z);
    }

    private static final class Script extends Random {

        private static final long serialVersionUID = 1L;
        private final StringBuilder trace = new StringBuilder();
        private final int[] gates;
        private int attempt;
        private int column;
        private int height;

        private Script(int... gates) {
            this.gates = gates;
        }

        @Override
        public int nextInt(int bound) {
            assertEquals(10, bound);
            trace.append('G');
            return gates[attempt++];
        }

        @Override
        protected int next(int bits) {
            throw new AssertionError("Unexpected random draw");
        }

        private List<OverworldOreStart> run(Resource resource, Column[] columns, double... heights) {
            return OverworldOreBatch.starts(resource, this, () -> {
                trace.append('C');
                return columns[column++];
            }, () -> {
                trace.append('H');
                return heights[height++];
            });
        }
    }
}
