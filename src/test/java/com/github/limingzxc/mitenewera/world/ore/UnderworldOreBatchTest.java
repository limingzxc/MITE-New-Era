package com.github.limingzxc.mitenewera.world.ore;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Random;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.ore.OreAttemptRules.Resource;
import com.github.limingzxc.mitenewera.world.ore.UnderworldOreAttemptFlow.Attempt;
import com.github.limingzxc.mitenewera.world.ore.UnderworldOreAttemptFlow.Column;
import com.github.limingzxc.mitenewera.world.ore.UnderworldOreHeight.Kind;

public class UnderworldOreBatchTest {

    private static final Column FIRST = new Column(3, 7);
    private static final Column SECOND = new Column(1, 9);

    @Test
    public void missingBudgetConsumesNothing() {
        assertEmptyBatch(Resource.DIRT, Kind.NON_ORE, 120, 0);
        assertEmptyBatch(Resource.COAL, Kind.OTHER_ORE, 120, 0);
        assertEmptyBatch(Resource.INFESTED_STONE, Kind.NON_ORE, 0, 0);
    }

    @Test
    public void allMissesConsumeExactlyTheUndergroundGates() {
        assertEmptyBatch(Resource.COPPER, Kind.OTHER_ORE, 0, 40);
        assertEmptyBatch(Resource.COPPER, Kind.OTHER_ORE, 120, 320);
        assertEmptyBatch(Resource.ADAMANTIUM, Kind.ADAMANTIUM, 0, 5);
        assertEmptyBatch(Resource.INFESTED_STONE, Kind.NON_ORE, 120, 400);
    }

    @Test
    public void gravelKeepsItsBaseBudgetAndFullHeightWithAnOffset() {
        Script script = new Script();
        script.miss(299);
        script.hit(FIRST);
        script.draw(256, 255);

        List<Attempt> starts = script.run(Resource.GRAVEL, Kind.NON_ORE, 120);
        assertEquals(1, starts.size());
        assertStart(starts.get(0), 300, 299, FIRST, 255);
    }

    @Test
    public void everyZeroOffsetAdamantiumHitUsesTheFullHeight() {
        Script script = new Script();
        for (int i = 0; i < 5; i++) {
            script.hit(FIRST);
            script.draw(256, 255);
        }

        List<Attempt> starts = script.run(Resource.ADAMANTIUM, Kind.ADAMANTIUM, 0);
        assertEquals(5, starts.size());
        for (int i = 0; i < 5; i++) assertStart(starts.get(i), 5, i, FIRST, 255);
    }

    @Test
    public void adamantiumKeepsFirstConsecutiveAndLastHitsWithoutShiftingHeight() {
        Script script = new Script();
        script.hit(FIRST);
        script.draw(136, 135);
        script.hit(SECOND);
        script.draw(136, 0);
        script.miss(77);
        script.hit(FIRST);
        script.draw(136, 135);

        List<Attempt> starts = script.run(Resource.ADAMANTIUM, Kind.ADAMANTIUM, 120);
        assertEquals(3, starts.size());
        assertStart(starts.get(0), 80, 0, FIRST, 135);
        assertStart(starts.get(1), 80, 1, SECOND, 0);
        assertStart(starts.get(2), 80, 79, FIRST, 135);
        assertThrows(UnsupportedOperationException.class, starts::clear);
    }

    @Test
    public void copperChoosesAColumnBeforeEachHeightBranchAndFinishesAfterHits() {
        Script script = new Script();
        script.miss(1);
        script.hit(SECOND);
        script.draw(4, 2);
        script.draw(136, 135);
        script.hit(FIRST);
        script.draw(4, 3);
        script.draw(256, 255);
        script.miss(317);

        List<Attempt> starts = script.run(Resource.COPPER, Kind.OTHER_ORE, 120);
        assertEquals(2, starts.size());
        assertStart(starts.get(0), 320, 1, SECOND, 135);
        assertStart(starts.get(1), 320, 2, FIRST, 255);
    }

    private static void assertEmptyBatch(Resource resource, Kind kind, int offset, int gates) {
        Script script = new Script();
        script.miss(gates);
        assertTrue(
            script.run(resource, kind, offset)
                .isEmpty());
    }

    private static void assertStart(Attempt start, int budget, int index, Column column, int y) {
        assertEquals(budget, start.getBudget());
        assertEquals(index, start.getAttemptIndex());
        assertSame(column, start.getColumn());
        assertEquals(y, start.getY());
    }

    private static final class Script extends Random {

        private static final long serialVersionUID = 1L;
        private static final int COLUMN_PROBE = 37;
        private final Deque<int[]> draws = new ArrayDeque<>();
        private final Deque<Column> columns = new ArrayDeque<>();

        void draw(int bound, int value) {
            draws.add(new int[] { bound, value });
        }

        void miss(int count) {
            for (int i = 0; i < count; i++) draw(10, 9);
        }

        void hit(Column column) {
            draw(10, 0);
            draw(COLUMN_PROBE, 0);
            columns.add(column);
        }

        @Override
        public int nextInt(int bound) {
            int[] step = draws.remove();
            assertEquals(step[0], bound);
            return step[1];
        }

        @Override
        protected int next(int bits) {
            throw new AssertionError("Unexpected random draw");
        }

        List<Attempt> run(Resource resource, Kind kind, int offset) {
            List<Attempt> starts = UnderworldOreBatch.collect(resource, kind, offset, this, source -> {
                assertSame(this, source);
                source.nextInt(COLUMN_PROBE);
                return columns.remove();
            });
            assertTrue("Unconsumed draws", draws.isEmpty());
            assertTrue("Unselected columns", columns.isEmpty());
            for (Attempt start : starts) {
                assertSame(resource, start.getResource());
                assertSame(kind, start.getKind());
                assertEquals(offset, start.getOffset());
            }
            return starts;
        }
    }
}
