package com.github.limingzxc.mitenewera.world.ore;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import java.util.Optional;
import java.util.Random;

import org.junit.Test;
import org.junit.runner.JUnitCore;

import com.github.limingzxc.mitenewera.world.ore.OreAttemptRules.Resource;
import com.github.limingzxc.mitenewera.world.ore.OverworldVeinSize.Outcome;
import com.github.limingzxc.mitenewera.world.ore.OverworldVeinSize.UnderworldResult;
import com.github.limingzxc.mitenewera.world.ore.UnderworldOreAttemptFlow.Attempt;
import com.github.limingzxc.mitenewera.world.ore.UnderworldOreAttemptFlow.Column;
import com.github.limingzxc.mitenewera.world.ore.UnderworldOreHeight.Kind;
import com.github.limingzxc.mitenewera.world.ore.UnderworldVeinStart.Block;

/** F06-13 / WORLD-014, 016, 017. Feed the actual eligibility result straight into sizing. */
public class UnderworldVeinSizeTest implements UnderworldVeinStart.Facts {

    private final Column column = new Column(-7, 13);
    private Attempt queried;

    public static void main(String[] args) {
        JUnitCore.main(UnderworldVeinSizeTest.class.getName());
    }

    @Test
    public void unsupportedGravel() {
        Optional<UnderworldVeinStart> rejected = start(Resource.GRAVEL, Kind.NON_ORE, 120, 255);
        assertFalse(rejected.isPresent());
        check(rejected, Outcome.REJECTED, 0);
    }

    @Test
    public void adamantiumAtZero() {
        check(start(Resource.ADAMANTIUM, Kind.ADAMANTIUM, 120, 0), Outcome.TARGET, 4, 1);
    }

    @Test
    public void adamantiumAt135() {
        check(start(Resource.ADAMANTIUM, Kind.ADAMANTIUM, 120, 135), Outcome.TARGET, 5, 1, 0, 0);
    }

    @Test
    public void lowCopperAt135() {
        check(start(Resource.COPPER, Kind.OTHER_ORE, 120, 0, 135), Outcome.TARGET, 5, 1);
    }

    @Test
    public void allCopperHeights() {
        for (int y = 0; y <= 255; y++) {
            // Rational form of 6 * (1.5 - y/255). Only the upper endpoint triggers the small-vein coin.
            int expected = (765 - 2 * y) / 85;
            Object[] draws = y == 255 ? new Object[] { 1, 1 } : new Object[] { 1 };
            check(ore(Resource.COPPER, y), Outcome.TARGET, expected, draws);
        }
    }

    @Test
    public void emptyAtThree() {
        check(start(Resource.COPPER, Kind.OTHER_ORE, 120, 3, 255), Outcome.EMPTY, 0, 1, 0, 1);
    }

    @Test
    public void doubleAtThree() {
        check(start(Resource.COPPER, Kind.OTHER_ORE, 120, 3, 255), Outcome.TARGET, 6, 1, 0, 0);
    }

    @Test
    public void disabledDepth() {
        check(start(Resource.INFESTED_STONE, Kind.NON_ORE, 120, 0), Outcome.TARGET, 3, 1, 1);
        check(start(Resource.INFESTED_STONE, Kind.NON_ORE, 120, 255), Outcome.TARGET, 3, 1, 1);
        check(ore(Resource.REDSTONE, 255), Outcome.TARGET, 5, 1);
    }

    private static Object[] aboveFour() {
        float up = .9375f;
        return new Object[] { 0, up, 0, up, 0, up, 0, up, 0, up, 0, up, 0, up, 1 };
    }

    @Test
    public void capBeforeDepth() {
        check(ore(Resource.GOLD, 0), Outcome.TARGET, 24, aboveFour());
        check(ore(Resource.GOLD, 255), Outcome.TARGET, 8, aboveFour());
    }

    @Test
    public void finalBlockLimit() {
        check(ore(Resource.COPPER, 0), Outcome.TARGET, 32, aboveFour());
    }

    @Test
    public void oneBlock() {
        check(ore(Resource.MITHRIL, 255), Outcome.TARGET, 3, 1, 1, Promotion.ONE_HIT);
        check(ore(Resource.MITHRIL, 255), Outcome.EMPTY, 0, 1, 1, Promotion.ONE_MISS);
    }

    @Test
    public void twoBlocks() {
        check(ore(Resource.GOLD, 255), Outcome.TARGET, 3, 1, 1, Promotion.TWO_HIT);
        check(ore(Resource.GOLD, 255), Outcome.EMPTY, 0, 1, 1, Promotion.TWO_MISS);
    }

    @Test
    public void belowOne() {
        check(ore(Resource.MITHRIL, 255), Outcome.EMPTY, 0, 0, 0f, 0, 0f, 1, 1);
    }

    private Optional<UnderworldVeinStart> ore(Resource resource, int y) {
        return start(resource, Kind.OTHER_ORE, 0, y);
    }

    private Optional<UnderworldVeinStart> start(Resource resource, Kind kind, int offset, int... heightDraws) {
        queried = null;
        Random random = new Random() {

            private static final long serialVersionUID = 1L;
            private boolean gate = true;
            private int index;

            @Override
            public int nextInt(int bound) {
                if (gate) {
                    gate = false;
                    assertEquals(10, bound);
                    return 0;
                }
                return heightDraws[index++];
            }

            @Override
            protected int next(int bits) {
                throw new AssertionError("Unexpected start draw");
            }
        };
        Optional<UnderworldVeinStart> result = UnderworldVeinStart
            .tryOnce(resource, kind, offset, 0, random, r -> column, this);
        assertEquals(heightDraws[heightDraws.length - 1], queried.getY());
        result.ifPresent(eligible -> assertSame(queried, eligible.getAttempt()));
        return result;
    }

    @Override
    public Block blockAt(Attempt start) {
        assertNull(queried);
        assertSame(column, start.getColumn());
        queried = start;
        return Block.TARGET;
    }

    @Override
    public boolean hasSupportBelow(Attempt start) {
        assertSame(queried, start);
        assertSame(Resource.GRAVEL, start.getResource());
        return false;
    }

    private static void check(Optional<UnderworldVeinStart> start, Outcome outcome, int blocks, Object... draws) {
        Script script = new Script(draws);
        UnderworldResult result = OverworldVeinSize.sampleUnderworld(start, script, script);
        assertSame(start.orElse(null), result.start.orElse(null));
        assertEquals(outcome, result.outcome);
        assertEquals(blocks, result.targetBlocks);
        assertEquals(draws.length, script.used);
    }

    private enum Promotion {
        ONE_HIT,
        ONE_MISS,
        TWO_HIT,
        TWO_MISS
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
            Promotion event = (Promotion) draws[used++];
            assertEquals(event == Promotion.ONE_HIT || event == Promotion.ONE_MISS ? 1 : 2, chancesInThree);
            return event == Promotion.ONE_HIT || event == Promotion.TWO_HIT;
        }

        @Override
        protected int next(int bits) {
            throw new AssertionError("Unexpected random draw");
        }
    }
}
