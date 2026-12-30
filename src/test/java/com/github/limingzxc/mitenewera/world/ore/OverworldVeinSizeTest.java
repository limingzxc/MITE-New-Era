package com.github.limingzxc.mitenewera.world.ore;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

import java.util.Random;
import java.util.stream.DoubleStream;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.ore.OreAttemptRules.Resource;
import com.github.limingzxc.mitenewera.world.ore.OverworldOreStart.Column;
import com.github.limingzxc.mitenewera.world.ore.OverworldVeinSize.Outcome;

/** F06-05 / WORLD-017. Integer coins, float draws and supplied promotion facts share one ordered script. */
public class OverworldVeinSizeTest {

    private final OverworldOreStart start = suppliedStart(0);

    private static OverworldOreStart suppliedStart(double relativeHeight) {
        Script gate = new Script(Event.GATE_HIT);
        // F06-03 returns just a position. Each size vector supplies its own base count.
        DoubleStream heights = DoubleStream.of(relativeHeight, .999);
        OverworldOreStart start = OverworldOreStart
            .attempt(Resource.IRON, gate, () -> new Column(3, 11), heights.iterator()::nextDouble)
            .get();
        gate.assertExhausted();
        return start;
    }

    @Test
    public void missingOrUnsuitableStartConsumesNothing() {
        assertRejected(null, true, true, 6);
        assertRejected(start, false, true, 6);
        assertRejected(start, true, false, 6);
        assertRejected(start, false, false, 6);
    }

    @Test
    public void nonpositiveBaseConsumesNothing() {
        assertRejected(start, true, true, 0);
        assertRejected(start, true, true, -1);
    }

    @Test
    public void baseSixWithoutScalingKeepsTheSuppliedStartAndTargetsSix() {
        assertEquals(0, start.y);
        assertTarget(6, 6, 1);
    }

    @Test
    public void highStartUsesTheSameBaseWithoutDepthAmplification() {
        OverworldOreStart high = suppliedStart(.99);
        assertEquals(64, high.y);
        Script script = new Script(1);
        OverworldVeinSize result = OverworldVeinSize.sample(high, true, true, 6, script, script);
        assertSame(high, result.start);
        assertEquals(Outcome.TARGET, result.outcome);
        assertEquals(6, result.targetBlocks);
        script.assertExhausted();
    }

    @Test
    public void roundsEachDoubleProductBackToFloat() {
        // Exact nextFloat inputs. The two products with base 6 are 3.99999976f and 8.0f.
        assertTarget(6, 3, 0, .125f, 0, 4479938 / 16777216f, 1);
        assertTarget(6, 8, 0, .9375f, 0, 9957434 / 16777216f, 1);
    }

    @Test
    public void capsScaleOnlyAfterTheLastDraw() {
        // Seven factors take scale above 5. A subsequent shrink brings it back below 4.
        float up = .9375f;
        assertTarget(6, 24, 0, up, 0, up, 0, up, 0, up, 0, up, 0, up, 0, up, 1);
        assertTarget(6, 21, 0, up, 0, up, 0, up, 0, up, 0, up, 0, up, 0, up, 0, 0f, 1);
    }

    @Test
    public void capsFinalTargetAtThirtyTwo() {
        assertTarget(32, 32, 1);
        assertTarget(32, 32, 0, .75f, 1);
        assertTarget(32, 31, 0, .46875f, 1);
    }

    @Test
    public void threeAndAHalfSkipsBothSmallVeinCoinsBeforeTruncation() {
        assertTarget(5, 3, 0, 0f, 1);
    }

    @Test
    public void exactlyThreeTakesTheFirstCoinAndOnlyZeroTakesTheSecond() {
        assertTarget(3, 3, 1, 1);
        assertEmpty(3, 1, 0, 1);
        assertTarget(3, 6, 1, 0, 0);
    }

    @Test
    public void doublesBeforeTruncatingAndDoesNotRepeatTheCoins() {
        // 4 * .7f doubles to 5.6, and 3 * .7f^2 doubles to about 2.94.
        assertTarget(4, 5, 0, 0f, 1, 0, 0);
        assertTarget(3, 3, 0, 0f, 0, 0f, 1, 0, 0, Event.TWO_HIT);
    }

    @Test
    public void belowOneStillChecksTheCoinsButHasNoPromotionUnlessDoubledToOne() {
        assertEmpty(3, 0, 0f, 0, 0f, 0, 0f, 0, 0f, 1, 1);
        assertTarget(3, 3, 0, 0f, 0, 0f, 0, 0f, 0, 0f, 1, 0, 0, Event.ONE_HIT);
    }

    @Test
    public void oneBlockUsesOneThirdIncludingTheDocumentedMissOnDrawOne() {
        assertTarget(3, 3, 0, 0f, 0, 0f, 1, 1, Event.ONE_HIT);
        assertEmpty(3, 0, 0f, 0, 0f, 1, 1, Event.ONE_MISS_ON_DRAW_ONE);
    }

    @Test
    public void twoBlocksUseTheSuppliedTwoThirdsEvent() {
        assertTarget(3, 3, 0, 0f, 1, 1, Event.TWO_HIT);
        assertEmpty(3, 0, 0f, 1, 1, Event.TWO_MISS);
    }

    @Test
    public void invalidCoinOrScaleDrawFailsWithoutRetrying() {
        assertInvalid(2);
        assertInvalid(1, -1);
        assertInvalid(1, 0, 2);
        assertInvalid(0, Float.NaN);
        assertInvalid(0, 1f);
        assertInvalid(0, -.01f);
    }

    private void assertRejected(OverworldOreStart candidate, boolean exists, boolean target, int base) {
        Script script = new Script();
        OverworldVeinSize result = OverworldVeinSize.sample(candidate, exists, target, base, script, script);
        assertEquals(Outcome.REJECTED, result.outcome);
        assertEquals(0, result.targetBlocks);
        script.assertExhausted();
    }

    private void assertTarget(int base, int expected, Object... draws) {
        OverworldVeinSize result = sample(base, draws);
        assertEquals(Outcome.TARGET, result.outcome);
        assertEquals(expected, result.targetBlocks);
    }

    private void assertEmpty(int base, Object... draws) {
        OverworldVeinSize result = sample(base, draws);
        assertEquals(Outcome.EMPTY, result.outcome);
        assertEquals(0, result.targetBlocks);
    }

    private OverworldVeinSize sample(int base, Object... draws) {
        Script script = new Script(draws);
        OverworldVeinSize result = OverworldVeinSize.sample(start, true, true, base, script, script);
        assertSame(start, result.start);
        script.assertExhausted();
        return result;
    }

    private void assertInvalid(Object... draws) {
        Script script = new Script(draws);
        assertThrows(
            IllegalArgumentException.class,
            () -> OverworldVeinSize.sample(start, true, true, 3, script, script));
        script.assertExhausted();
    }

    private enum Event {
        GATE_HIT,
        ONE_HIT,
        ONE_MISS_ON_DRAW_ONE,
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
            if (draws[used] == Event.GATE_HIT) {
                assertEquals(10, bound);
                used++;
                return 0;
            }
            if (draws[used] == Event.ONE_MISS_ON_DRAW_ONE) {
                assertEquals(3, bound);
                used++;
                return 1;
            }
            assertEquals(2, bound);
            return (Integer) draws[used++];
        }

        @Override
        public float nextFloat() {
            return (Float) draws[used++];
        }

        @Override
        protected int next(int bits) {
            throw new AssertionError("Unexpected random draw");
        }

        @Override
        public boolean hits(int chancesInThree) {
            if (draws[used] == Event.ONE_MISS_ON_DRAW_ONE) {
                assertEquals(1, chancesInThree);
                assertEquals(1, nextInt(3));
                return false;
            }
            Event event = (Event) draws[used++];
            assertEquals(event == Event.ONE_HIT ? 1 : 2, chancesInThree);
            return event != Event.TWO_MISS;
        }

        private void assertExhausted() {
            assertEquals(draws.length, used);
        }
    }
}
