package com.github.limingzxc.mitenewera.world.ore;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

import java.util.Random;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.ore.OreAttemptRules.Resource;
import com.github.limingzxc.mitenewera.world.ore.OverworldOreStart.Column;
import com.github.limingzxc.mitenewera.world.ore.OverworldVeinExpansion.Axis;
import com.github.limingzxc.mitenewera.world.ore.OverworldVeinSize.Outcome;

/** F06-08 / WORLD-017. One supplied start, scripted sizing and a finite line of replaceable cells. */
public class OverworldVeinPlacementTest {

    private final OverworldOreStart start = OverworldOreStart
        .attempt(Resource.LAPIS_LAZULI, new Random(0), () -> new Column(3, 11), () -> .5)
        .get();

    @Test
    public void invalidStartsRejectBeforeSizingOrPlacement() {
        checkRejected(null, true, true);
        checkRejected(start, false, true);
        checkRejected(start, true, false);
    }

    private static void checkRejected(OverworldOreStart candidate, boolean exists, boolean isTargetBlock) {
        Draws none = new Draws();
        Line line = new Line(1);
        OverworldVeinPlacement result = OverworldVeinPlacement
            .place(candidate, exists, isTargetBlock, 6, false, 7, 24, none, none, line, line);
        assertSame(candidate, result.size.start);
        assertEquals(Outcome.REJECTED, result.size.outcome);
        assertEquals(0, result.size.targetBlocks);
        assertEquals(0, result.placedBlocks);
        none.checkConsumed();
        line.check(0, 0, 0);
    }

    @Test
    public void smallVeinCoinReturnsEmptyWithoutExpansion() {
        Line line = new Line(3);
        place(3, false, 7, 24, new Draws(1, 0, 1), line, 0);
        line.check(0, 0, 0);
    }

    @Test
    public void missedOneInThreePromotionReturnsEmptyWithoutExpansion() {
        Line line = new Line(3);
        place(1, false, 7, 24, new Draws(1, 1, Promotion.MISS_ONE), line, 0);
        line.check(0, 0, 0);
    }

    @Test
    public void blockedNeighborsLeaveOnePlacedAgainstATargetOfSix() {
        Line line = new Line(1);
        place(6, false, 7, 24, new Draws(1), line, 6);
        line.check(1, 17, 16);
    }

    @Test
    public void fullTargetStopsBeforeTheSeventhReplaceableCell() {
        Line line = new Line(7);
        place(6, false, 7, 24, new Draws(1), line, 6);
        line.check(6, 6, 5);
    }

    @Test
    public void depthBoundsDetermineTheExpansionBudget() {
        Line shortRange = new Line(9);
        place(8, true, 8, 24, new Draws(1), shortRange, 8);
        shortRange.check(8, 8, 7);

        Line high = new Line(9);
        place(8, true, 7, 24, new Draws(1), high, 4);
        high.check(4, 4, 3);
    }

    @Test
    public void successfulPromotionExpandsToThreeAfterScaling() {
        Line line = new Line(5);
        place(4, false, 7, 24, new Draws(0, 0f, 1, 1, Promotion.HIT_TWO), line, 3);
        line.check(3, 3, 2);
    }

    private void place(int base, boolean depth, int minY, int maxY, Draws draws, Line line, int target) {
        OverworldVeinPlacement result = OverworldVeinPlacement
            .place(start, true, true, base, depth, minY, maxY, draws, draws, line, line);
        assertSame(start, result.size.start);
        assertEquals(target == 0 ? Outcome.EMPTY : Outcome.TARGET, result.size.outcome);
        assertEquals(target, result.size.targetBlocks);
        assertEquals(line.placed, result.placedBlocks);
        draws.checkConsumed();
    }

    private enum Promotion {
        MISS_ONE,
        HIT_TWO
    }

    private static final class Draws extends Random implements OverworldVeinSize.Promotion {

        private static final long serialVersionUID = 1L;
        private final Object[] values;
        private int used;

        private Draws(Object... values) {
            this.values = values;
        }

        @Override
        public int nextInt(int bound) {
            assertEquals(2, bound);
            return (Integer) values[used++];
        }

        @Override
        public float nextFloat() {
            return (Float) values[used++];
        }

        @Override
        public boolean hits(int chancesInThree) {
            Promotion event = (Promotion) values[used++];
            assertEquals(event == Promotion.MISS_ONE ? 1 : 2, chancesInThree);
            return event == Promotion.HIT_TWO;
        }

        @Override
        protected int next(int bits) {
            throw new AssertionError("Unexpected random draw");
        }

        private void checkConsumed() {
            assertEquals(values.length, used);
        }
    }

    /** Only the start and the following cells along -Z are replaceable, each once. */
    private static final class Line implements OverworldVeinExpansion.Grid, OverworldVeinExpansion.Directions {

        private final int length;
        private int placed;
        private int attempts;
        private int axes;
        private int signs;

        private Line(int length) {
            this.length = length;
        }

        @Override
        public boolean tryPlace(int x, int y, int z) {
            attempts++;
            if (x != 3 || y != 24 || z != 11 - placed || placed == length) return false;
            placed++;
            return true;
        }

        @Override
        public Axis nextAxis() {
            axes++;
            return Axis.Z;
        }

        @Override
        public boolean nextPositive() {
            signs++;
            return false;
        }

        private void check(int blocks, int calls, int directions) {
            assertEquals(blocks, placed);
            assertEquals(calls, attempts);
            assertEquals(directions, axes);
            assertEquals(directions, signs);
        }
    }
}
