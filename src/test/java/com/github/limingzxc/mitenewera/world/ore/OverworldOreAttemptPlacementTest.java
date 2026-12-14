package com.github.limingzxc.mitenewera.world.ore;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

import java.util.Optional;
import java.util.Random;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.ore.OreAttemptRules.Resource;
import com.github.limingzxc.mitenewera.world.ore.OverworldOreStart.Column;
import com.github.limingzxc.mitenewera.world.ore.OverworldVeinExpansion.Axis;
import com.github.limingzxc.mitenewera.world.ore.OverworldVeinSize.Outcome;

/** F06-09 / WORLD-014, WORLD-015, WORLD-017. Trace every input of one public attempt. */
public class OverworldOreAttemptPlacementTest {

    private static final String HIT = "gate column height height exists target";
    private static final String GOLD_RETRY = "gate column height height height height exists target coin";

    @Test
    public void noBudgetConsumesNothing() {
        Script script = new Script();
        assertFalse(
            script.attempt(Resource.ADAMANTIUM)
                .isPresent());
        script.checkTrace("");
    }

    @Test
    public void missedGateConsumesJustOneDraw() {
        Script script = new Script();
        script.gate = 9;
        assertFalse(
            script.attempt(Resource.GOLD)
                .isPresent());
        script.checkTrace("gate");
    }

    @Test
    public void invalidHeightStopsBeforeAnyWorldQuery() {
        Script script = new Script();
        assertThrows(IllegalArgumentException.class, () -> script.attempt(Resource.GOLD, .25, Double.NaN));
        script.checkTrace("gate column height height");
    }

    @Test
    public void missingStartSkipsTargetCheckAndSizing() {
        Script script = new Script();
        script.exists = false;
        script.attempt(Resource.COPPER, .25, 0);
        script.check(51, Outcome.REJECTED, 0, 0, 0, "gate column height height exists");
    }

    @Test
    public void nonTargetRejectsAtTheSelectedPositionBeforeSizing() {
        Script script = new Script();
        script.x = 12;
        script.z = 5;
        script.replaceable = false;
        script.attempt(Resource.LAPIS_LAZULI, .75, .25);
        script.check(24, Outcome.REJECTED, 0, 0, 0, HIT);
    }

    @Test
    public void smallVeinCoinReturnsEmptyWithoutTouchingGrid() {
        Script script = new Script(1, 0, 1);
        script.attempt(Resource.DIAMOND, 0, .5);
        script.check(0, Outcome.EMPTY, 0, 0, 0, HIT + " coin coin coin");
    }

    @Test
    public void missedPromotionAtInfestedStoneCeilingKeepsEmptyResult() {
        Script script = new Script(1, 1);
        script.attempt(Resource.INFESTED_STONE, .98, .99);
        script.check(24, Outcome.EMPTY, 0, 0, 0, HIT + " coin coin promote1");
    }

    @Test
    public void hitPromotionAtGoldCeilingPlacesExactlyThree() {
        Script script = new Script(1, 1);
        script.promote = true;
        script.attempt(Resource.GOLD, .98, .99);
        script.check(48, Outcome.TARGET, 3, 3, 2, HIT + " coin coin promote2");
    }

    @Test
    public void goldHeightRetryAndBlockedNeighborsPreserveTargetFive() {
        Script script = new Script(1);
        script.onlyStart = true;
        script.attempt(Resource.GOLD, .8, .2, .2, .8);
        script.check(9, Outcome.TARGET, 5, 1, 16, GOLD_RETRY);
    }

    @Test
    public void goldHeightRetryOnAnotherColumnStopsAtFivePlacements() {
        Script script = new Script(1);
        script.x = 1;
        script.z = 13;
        script.attempt(Resource.GOLD, .8, .2, .2, .8);
        script.check(9, Outcome.TARGET, 5, 5, 4, GOLD_RETRY);
    }

    @Test
    public void sizeLoopConsumesItsFloatBetweenCoinsBeforePlacement() {
        Script script = new Script(0, 1);
        script.attempt(Resource.REDSTONE, .25, .75);
        script.check(6, Outcome.TARGET, 3, 3, 2, HIT + " coin scale coin");
    }

    @Test
    public void highBiasedResourcesKeepTheirUnscaledCounts() {
        checkFull(Resource.DIRT, .75, .25, 104, 32, 1);
        checkFull(Resource.GRAVEL, .75, .25, 102, 32, 1);
        checkFull(Resource.COAL, .75, .25, 76, 16, 1);
    }

    @Test
    public void redstoneDiamondAndLapisDoNotScaleAtTheirFloors() {
        checkFull(Resource.REDSTONE, 0, .5, 0, 5, 1);
        checkFull(Resource.DIAMOND, 0, .5, 0, 3, 1, 1);
        checkFull(Resource.LAPIS_LAZULI, 0, 0, 8, 3, 1, 1);
    }

    @Test
    public void scaledResourcesUseTheirOwnBaseAtTheFloor() {
        Script copper = new Script(1);
        copper.attempt(Resource.COPPER, .75, 0, .5);
        copper.check(0, Outcome.TARGET, 9, 9, 8, "gate column height height height exists target coin");
        checkFull(Resource.SILVER, 0, .5, 0, 9, 1);
        checkFull(Resource.IRON, 0, .5, 0, 9, 1);
        checkFull(Resource.GOLD, 0, .5, 0, 6, 1);
        checkFull(Resource.MITHRIL, 0, .5, 0, 4, 1);
        checkFull(Resource.INFESTED_STONE, 0, .5, 0, 4, 1);
    }

    @Test
    public void exactDepthThresholdUsesTheSmallVeinCoinForEachScaledResource() {
        checkFull(Resource.COPPER, .25, .999, 128, 3, 1, 1);
        checkFull(Resource.SILVER, .99, .999, 96, 3, 1, 1);
        checkFull(Resource.IRON, .99, .999, 64, 3, 1, 1);
        checkFull(Resource.GOLD, .75, .875, 36, 3, 1, 1);
        checkFull(Resource.MITHRIL, .5, .75, 16, 3, 1, 1);
        checkFull(Resource.INFESTED_STONE, .5, .75, 12, 3, 1, 1);
    }

    private static void checkFull(Resource resource, double first, double second, int y, int target, int... coins) {
        Script script = new Script(coins);
        script.attempt(resource, first, second);
        script.check(y, Outcome.TARGET, target, target, target - 1, HIT + (coins.length == 1 ? " coin" : " coin coin"));
    }

    /** Gate and size draws are separate so that passing the wrong source fails the test. */
    private static final class Script extends Random implements OverworldVeinExpansion.Directions {

        private static final long serialVersionUID = 1L;
        private final StringBuilder trace = new StringBuilder();
        private final int[] coins;
        private int coinIndex;
        private int heightIndex;
        private int gate;
        private int x = 3;
        private int z = 11;
        private boolean exists = true;
        private boolean replaceable = true;
        private boolean promote;
        private boolean onlyStart;
        private OverworldOreStart start;
        private Optional<OverworldVeinPlacement> result;
        private int placed;

        private Script(int... coins) {
            this.coins = coins;
        }

        private Optional<OverworldVeinPlacement> attempt(Resource resource, double... heights) {
            Random gateRandom = new Random(0) {

                private static final long serialVersionUID = 1L;

                @Override
                public int nextInt(int bound) {
                    trace.append(" gate");
                    assertEquals(10, bound);
                    return gate;
                }

                @Override
                protected int next(int bits) {
                    throw new AssertionError("Unexpected gate draw");
                }
            };
            result = OverworldOreAttemptPlacement.attempt(resource, gateRandom, () -> {
                trace.append(" column");
                return new Column(x, z);
            }, () -> {
                trace.append(" height");
                return heights[heightIndex++];
            }, position -> {
                trace.append(" exists");
                start = position;
                return exists;
            }, position -> {
                trace.append(" target");
                assertSame(start, position);
                return replaceable;
            }, this, chances -> {
                trace.append(" promote")
                    .append(chances);
                return promote;
            }, this::place, this);
            assertEquals(heights.length, heightIndex);
            return result;
        }

        @Override
        public int nextInt(int bound) {
            trace.append(" coin");
            assertEquals(2, bound);
            return coins[coinIndex++];
        }

        @Override
        public float nextFloat() {
            trace.append(" scale");
            return 0f;
        }

        @Override
        protected int next(int bits) {
            throw new AssertionError("Unexpected size draw");
        }

        @Override
        public Axis nextAxis() {
            trace.append(" axis");
            return Axis.X;
        }

        @Override
        public boolean nextPositive() {
            trace.append(" sign");
            return true;
        }

        private boolean place(int x, int y, int z) {
            trace.append(" place");
            assertEquals(this.x + placed, x);
            assertEquals(start.y, y);
            assertEquals(this.z, z);
            if (onlyStart && placed > 0) return false;
            placed++;
            return true;
        }

        private void check(int y, Outcome outcome, int target, int blocks, int directions, String beforeGrid) {
            OverworldVeinPlacement placement = result.get();
            assertSame(start, placement.size.start);
            assertEquals(x, start.x);
            assertEquals(z, start.z);
            assertEquals(y, start.y);
            assertEquals(outcome, placement.size.outcome);
            assertEquals(target, placement.size.targetBlocks);
            assertEquals(blocks, placement.placedBlocks);
            assertEquals(blocks, placed);
            StringBuilder expected = new StringBuilder(beforeGrid);
            if (target > 0) expected.append(" place");
            for (int i = 0; i < directions; i++) expected.append(" axis sign place");
            checkTrace(expected.toString());
        }

        private void checkTrace(String expected) {
            assertEquals(
                expected,
                trace.toString()
                    .trim());
            assertEquals(coins.length, coinIndex);
        }
    }
}
