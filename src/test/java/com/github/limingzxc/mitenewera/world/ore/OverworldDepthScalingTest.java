package com.github.limingzxc.mitenewera.world.ore;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

import java.util.Random;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.ore.OreAttemptRules.Resource;
import com.github.limingzxc.mitenewera.world.ore.OverworldOreStart.Column;
import com.github.limingzxc.mitenewera.world.ore.OverworldVeinSize.Outcome;

/** F06-06 / WORLD-017. Supply the interval independently of the position returned by F06-03. */
public class OverworldDepthScalingTest {

    @Test
    public void rangeIsTheDifferenceAndMustExceedSixteen() {
        OverworldOreStart low = startAt(8);
        for (int max : new int[] { 8, 23, 24, 25 }) {
            Script script = new Script(1);
            OverworldVeinSize result = OverworldVeinSize.sample(low, true, true, 8, true, 8, max, script, script);
            check(low, result, Outcome.TARGET, max == 25 ? 12 : 8, script);
        }
    }

    @Test
    public void usesHeightRelativeToTheLowerBoundWithFractionalDivision() {
        assertSize(8, 8, 12, 1);
        assertSize(16, 8, 10, 1);
        assertSize(24, 8, 8, 1);
        assertSize(40, 8, 4, 1);
    }

    @Test
    public void capsBeforeApplyingDepthAndOnlyLimitsTheFinalCountAfterwards() {
        float up = .9375f;
        Object[] aboveFour = { 0, up, 0, up, 0, up, 0, up, 0, up, 0, up, 0, up, 1 };
        assertSize(8, 4, 24, aboveFour);
        assertSize(40, 4, 8, aboveFour);
        assertSize(8, 6, 32, aboveFour);
    }

    @Test
    public void adjustedProductDecidesWhetherToFlipSmallVeinCoins() {
        assertSize(8, 3, 4, 1);
        assertSize(40, 6, 6, 1, 0, 0);
        assertSize(40, 6, 0, 1, 0, 1);
        assertSize(40, 5, 5, 1, 0, 0);
    }

    @Test
    public void truncatesAfterScalingAndPromotesOnlyOneOrTwoBlocks() {
        assertSize(40, 1, 0, 1, 1);
        assertSize(40, 3, 3, 1, 1, Hit.ONE);
        assertSize(40, 5, 3, 1, 1, Hit.TWO);
    }

    @Test
    public void disabledMatchesLegacyDrawsIncludingScaleAndPromotion() {
        OverworldOreStart high = startAt(40);
        Object[] draws = { 0, 0f, 1, 1, Hit.TWO };
        Script legacy = new Script(draws);
        check(high, OverworldVeinSize.sample(high, true, true, 3, legacy, legacy), Outcome.TARGET, 3, legacy);

        Script off = new Script(draws);
        check(high, OverworldVeinSize.sample(high, true, true, 3, false, 8, 40, off, off), Outcome.TARGET, 3, off);
    }

    @Test
    public void disabledIgnoresTheBounds() {
        OverworldOreStart low = startAt(8);
        Script off = new Script(1);
        check(low, OverworldVeinSize.sample(low, true, true, 6, false, 40, 8, off, off), Outcome.TARGET, 6, off);
    }

    @Test
    public void unsuitableStartsStillRejectWithoutDrawing() {
        OverworldOreStart low = startAt(8);
        Script none = new Script();
        check(null, OverworldVeinSize.sample(null, true, true, 6, true, 8, 40, none, none), Outcome.REJECTED, 0, none);
        check(low, OverworldVeinSize.sample(low, false, true, 6, true, 8, 40, none, none), Outcome.REJECTED, 0, none);
        check(low, OverworldVeinSize.sample(low, true, false, 6, true, 8, 40, none, none), Outcome.REJECTED, 0, none);
        check(low, OverworldVeinSize.sample(low, true, true, 0, true, 8, 40, none, none), Outcome.REJECTED, 0, none);
    }

    @Test
    public void invalidEnabledIntervalFailsBeforeDrawing() {
        assertInvalidInterval(40, 8);
        assertInvalidInterval(25, 48);
        assertInvalidInterval(0, 23);
    }

    private static void assertInvalidInterval(int min, int max) {
        OverworldOreStart middle = startAt(24);
        Script none = new Script();
        assertThrows(
            IllegalArgumentException.class,
            () -> OverworldVeinSize.sample(middle, true, true, 6, true, min, max, none, none));
    }

    private static OverworldOreStart startAt(int y) {
        // Seed 0 opens the gate. Give both lapis draws the midpoint of the requested Y bucket.
        double draw = (y - 8 + .5) / 33;
        OverworldOreStart start = OverworldOreStart
            .attempt(Resource.LAPIS_LAZULI, new Random(0), () -> new Column(3, 11), () -> draw)
            .get();
        assertEquals(y, start.y);
        return start;
    }

    private static void assertSize(int y, int base, int expected, Object... draws) {
        OverworldOreStart start = startAt(y);
        Script script = new Script(draws);
        OverworldVeinSize result = OverworldVeinSize.sample(start, true, true, base, true, 8, 40, script, script);
        check(start, result, expected == 0 ? Outcome.EMPTY : Outcome.TARGET, expected, script);
    }

    private static void check(OverworldOreStart start, OverworldVeinSize result, Outcome outcome, int blocks,
        Script script) {
        assertSame(start, result.start);
        assertEquals(outcome, result.outcome);
        assertEquals(blocks, result.targetBlocks);
        assertEquals(script.draws.length, script.used);
    }

    private enum Hit {
        ONE,
        TWO
    }

    private static final class Script extends Random implements OverworldVeinSize.Promotion {

        private static final long serialVersionUID = 1L;
        private final Object[] draws;
        private int used;

        private Script(Object... draws) {
            this.draws = draws;
        }

        @Override
        public int nextInt(int bound) {
            assertEquals(2, bound);
            return (Integer) draws[used++];
        }

        @Override
        public float nextFloat() {
            return (Float) draws[used++];
        }

        @Override
        public boolean hits(int chancesInThree) {
            Hit hit = (Hit) draws[used++];
            assertEquals(hit == Hit.ONE ? 1 : 2, chancesInThree);
            return true;
        }

        @Override
        protected int next(int bits) {
            throw new AssertionError("Unexpected random draw");
        }
    }
}
