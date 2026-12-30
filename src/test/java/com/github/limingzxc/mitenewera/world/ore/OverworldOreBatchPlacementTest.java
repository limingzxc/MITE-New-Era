package com.github.limingzxc.mitenewera.world.ore;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.ore.OreAttemptRules.Resource;
import com.github.limingzxc.mitenewera.world.ore.OverworldOreStart.Column;
import com.github.limingzxc.mitenewera.world.ore.OverworldVeinExpansion.Axis;
import com.github.limingzxc.mitenewera.world.ore.OverworldVeinSize.Outcome;

/** F06-10 / WORLD-014, WORLD-015, WORLD-017. Each script supplies one chunk and one resource. */
public class OverworldOreBatchPlacementTest {

    private static final String HIT = "gate column height height exists target ";
    private static final String STEP = "axis sign place ";
    private static final String THREE = "place " + STEP + STEP;

    @Test
    public void noBudgetConsumesNothing() {
        Script script = new Script();
        script.run(Resource.ADAMANTIUM);
        script.checkTrace("");
    }

    @Test
    public void allMissesKeepEverySlotAndConsumeOnlyGates() {
        int[] gates = new int[200];
        Arrays.fill(gates, 9);
        Script script = new Script(gates);
        script.run(Resource.DIRT);
        script.checkTrace(repeat("gate ", 200));
        script.checkMissesFrom(0);
    }

    @Test
    public void firstAndLastHitsPlaceAroundAMissARejectionAndAnEmptyReturn() {
        Script script = new Script(0, 8, 0, 0, 0);
        script.columns = new int[] { 2, 7, 8, 12 };
        script.missingX = 7;
        script.coins = new int[] { 1, 1, 1, 0, 1, 1, 1 };
        script.run(Resource.DIAMOND, .8, .2, 0, .5, .25, .5, .5, .75, .75, .9);

        script.checkTrace(
            "gate column height height height height exists target coin coin " + THREE
                + "gate gate column height height exists "
                + HIT
                + "coin coin coin "
                + HIT
                + "coin coin "
                + THREE);
        script.checkHit(0, 2, 0, Outcome.TARGET, 3, 3);
        assertFalse(
            script.results.get(1)
                .isPresent());
        script.checkHit(2, 7, 8, Outcome.REJECTED, 0, 0);
        script.checkHit(3, 8, 16, Outcome.EMPTY, 0, 0);
        script.checkHit(4, 12, 24, Outcome.TARGET, 3, 3);
        assertEquals(6, script.written.size());
    }

    @Test
    public void repeatedStartAndEarlierExpansionCellSeeTheSameWrites() {
        Script script = new Script(0, 0, 0, 4, 1);
        script.columns = new int[] { 2, 2, 3 };
        script.coins = new int[] { 1, 1 };
        script.run(Resource.LAPIS_LAZULI, 0, 0, 0, 0, 0, 0);

        script.checkTrace(HIT + "coin coin " + THREE + HIT + HIT + "gate gate ");
        script.checkHit(0, 2, 8, Outcome.TARGET, 3, 3);
        script.checkHit(1, 2, 8, Outcome.REJECTED, 0, 0);
        script.checkHit(2, 3, 8, Outcome.REJECTED, 0, 0);
        script.checkMissesFrom(3);
        assertEquals(new HashSet<>(Arrays.asList("2,8,6", "3,8,6", "4,8,6")), script.written);
    }

    @Test
    public void blockedNeighborsKeepTargetFiveAndOneWriteBeforeTheNextGate() {
        int[] gates = new int[20];
        Arrays.fill(gates, 1, 20, 9);
        Script script = new Script(gates);
        script.columns = new int[] { 4 };
        script.coins = new int[] { 1 };
        script.blockedX = 5;
        script.run(Resource.GOLD, .2, .8);

        script.checkTrace(HIT + "coin place " + repeat(STEP, 16) + repeat("gate ", 19));
        script.checkHit(0, 4, 9, Outcome.TARGET, 5, 1);
        script.checkMissesFrom(1);
        assertEquals(Collections.singleton("4,9,6"), script.written);
    }

    @Test
    public void promotionMissLeavesTheSameStartAvailableForTheNextHit() {
        Script script = new Script(0, 0, 1, 2, 3);
        script.columns = new int[] { 5, 5 };
        script.coins = new int[] { 1, 1, 1, 1 };
        script.promotions = new boolean[] { false, true };
        script.run(Resource.INFESTED_STONE, .98, .99, .98, .99);

        String promoted = HIT + "coin coin promote1 ";
        script.checkTrace(promoted + promoted + THREE + "gate gate gate ");
        script.checkHit(0, 5, 24, Outcome.EMPTY, 0, 0);
        script.checkHit(1, 5, 24, Outcome.TARGET, 3, 3);
        script.checkMissesFrom(2);
        assertEquals(3, script.written.size());
    }

    @Test
    public void invalidHeightStopsBeforeAnyGridQueryOrLaterGate() {
        Script script = new Script(9, 0, 0, 0, 0);
        script.columns = new int[] { 3 };
        assertThrows(IllegalArgumentException.class, () -> script.run(Resource.DIAMOND, .25, Double.NaN));
        assertEquals("gate gate column height height ", script.trace.toString());
    }

    private static String repeat(String event, int count) {
        return String.join("", Collections.nCopies(count, event));
    }

    private static final class Script implements OverworldVeinExpansion.Directions {

        private final StringBuilder trace = new StringBuilder();
        private final Set<String> written = new HashSet<>();
        private final int[] gates;
        private int[] columns = {};
        private int[] coins = {};
        private boolean[] promotions = {};
        private int column;
        private int height;
        private int promotion;
        private int missingX = -1;
        private int blockedX = -1;
        private List<Optional<OverworldVeinPlacement>> results;

        private Script(int... gates) {
            this.gates = gates;
        }

        private Random draws(String event, int expectedBound, int[] values) {
            return new Random(0) {

                private static final long serialVersionUID = 1L;
                private int index;

                @Override
                public int nextInt(int bound) {
                    trace.append(event);
                    assertEquals(expectedBound, bound);
                    return values[index++];
                }

                @Override
                protected int next(int bits) {
                    throw new AssertionError("Unexpected random draw");
                }
            };
        }

        private void run(Resource resource, double... heights) {
            results = OverworldOreBatchPlacement.place(resource, draws("gate ", 10, gates), () -> {
                trace.append("column ");
                return new Column(columns[column++], 6);
            }, () -> {
                trace.append("height ");
                return heights[height++];
            }, start -> {
                trace.append("exists ");
                return start.x != missingX;
            }, start -> {
                trace.append("target ");
                return !written.contains(key(start.x, start.y, start.z));
            }, draws("coin ", 2, coins), chances -> {
                trace.append("promote")
                    .append(chances)
                    .append(' ');
                return promotions[promotion++];
            }, this::place, this);
            assertEquals(gates.length, results.size());
            assertEquals(columns.length, column);
            assertEquals(heights.length, height);
            assertEquals(promotions.length, promotion);
        }

        private static String key(int x, int y, int z) {
            return x + "," + y + "," + z;
        }

        private boolean place(int x, int y, int z) {
            trace.append("place ");
            return x != blockedX && written.add(key(x, y, z));
        }

        @Override
        public Axis nextAxis() {
            trace.append("axis ");
            return Axis.X;
        }

        @Override
        public boolean nextPositive() {
            trace.append("sign ");
            return true;
        }

        private void checkTrace(String expected) {
            assertEquals(expected, trace.toString());
        }

        private void checkMissesFrom(int first) {
            for (int i = first; i < results.size(); i++) {
                assertFalse(
                    "attempt " + i,
                    results.get(i)
                        .isPresent());
            }
        }

        private void checkHit(int index, int x, int y, Outcome outcome, int target, int placed) {
            Optional<OverworldVeinPlacement> result = results.get(index);
            assertTrue("attempt " + index, result.isPresent());
            OverworldVeinPlacement placement = result.get();
            OverworldOreStart start = placement.size.start;
            assertEquals(x, start.x);
            assertEquals(y, start.y);
            assertEquals(6, start.z);
            assertEquals(outcome, placement.size.outcome);
            assertEquals(target, placement.size.targetBlocks);
            assertEquals(placed, placement.placedBlocks);
        }
    }
}
