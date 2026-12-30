package com.github.limingzxc.mitenewera.world.ore;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Random;

import org.junit.Test;
import org.junit.runner.JUnitCore;

import com.github.limingzxc.mitenewera.world.ore.OreAttemptRules.Resource;
import com.github.limingzxc.mitenewera.world.ore.UnderworldOreAttemptFlow.Attempt;
import com.github.limingzxc.mitenewera.world.ore.UnderworldOreAttemptFlow.Column;
import com.github.limingzxc.mitenewera.world.ore.UnderworldOreHeight.Kind;
import com.github.limingzxc.mitenewera.world.ore.UnderworldVeinStart.Block;

/** F06-12. Each test traces a single attempt, including all draws and fact queries. */
public class UnderworldVeinStartTest implements UnderworldVeinStart.Facts {

    private final List<String> trace = new ArrayList<>();
    private final Column column = new Column(-7, 13);
    private Block block = Block.TARGET;
    private boolean supported;
    private Attempt queried;

    public static void main(String[] args) {
        JUnitCore.main(UnderworldVeinStartTest.class.getName());
    }

    @Test
    public void missingBudget() {
        Optional<UnderworldVeinStart> result = attempt(Resource.COAL, Kind.OTHER_ORE, 120, 0);
        assertFalse(result.isPresent());
        assertTrace();
    }

    @Test
    public void exhaustedBudget() {
        Optional<UnderworldVeinStart> result = attempt(Resource.ADAMANTIUM, Kind.ADAMANTIUM, 120, 80);
        assertFalse(result.isPresent());
        assertTrace();
    }

    @Test
    public void missedGate() {
        Optional<UnderworldVeinStart> result = attempt(Resource.GRAVEL, Kind.NON_ORE, 120, 0, 9);
        assertFalse(result.isPresent());
        assertTrace("10");
    }

    @Test
    public void missingBlock() {
        block = Block.MISSING;
        Optional<UnderworldVeinStart> result = gravel();
        assertFalse(result.isPresent());
        assertTrace("10", "column", "256", "block");
    }

    @Test
    public void nonTargetBlock() {
        block = Block.NON_TARGET;
        Optional<UnderworldVeinStart> result = gravel();
        assertFalse(result.isPresent());
        assertTrace("10", "column", "256", "block");
    }

    @Test
    public void unsupportedGravel() {
        Optional<UnderworldVeinStart> result = gravel();
        assertFalse(result.isPresent());
        assertTrace("10", "column", "256", "block", "support");
    }

    @Test
    public void supportedGravel() {
        supported = true;
        Optional<UnderworldVeinStart> result = gravel();
        assertTrace("10", "column", "256", "block", "support");
        assertStart(result.get(), 300, 255, 32, false);
    }

    @Test
    public void adamantiumUpperBound() {
        Optional<UnderworldVeinStart> result = attempt(Resource.ADAMANTIUM, Kind.ADAMANTIUM, 120, 79, 0, 135);
        assertTrace("10", "column", "136", "block");
        assertStart(result.get(), 80, 135, 3, true);
    }

    @Test
    public void adamantiumStillRequiresTarget() {
        block = Block.NON_TARGET;
        Optional<UnderworldVeinStart> result = attempt(Resource.ADAMANTIUM, Kind.ADAMANTIUM, 120, 0, 0, 12);
        assertFalse(result.isPresent());
        assertTrace("10", "column", "136", "block");
    }

    @Test
    public void infestedStoneNeedsNoSupport() {
        Optional<UnderworldVeinStart> result = attempt(Resource.INFESTED_STONE, Kind.NON_ORE, 120, 399, 0, 201);
        assertTrace("10", "column", "256", "block");
        assertStart(result.get(), 400, 201, 3, false);
    }

    @Test
    public void zeroOffsetCopper() {
        Optional<UnderworldVeinStart> result = attempt(Resource.COPPER, Kind.OTHER_ORE, 0, 39, 0, 0);
        assertTrace("10", "column", "256", "block");
        assertStart(result.get(), 40, 0, 6, true);
    }

    private Optional<UnderworldVeinStart> gravel() {
        return attempt(Resource.GRAVEL, Kind.NON_ORE, 120, 299, 0, 255);
    }

    private Optional<UnderworldVeinStart> attempt(Resource resource, Kind kind, int offset, int index, int... draws) {
        Random random = new Random() {

            private static final long serialVersionUID = 1L;
            private int cursor;

            @Override
            public int nextInt(int bound) {
                trace.add(Integer.toString(bound));
                return draws[cursor++];
            }

            @Override
            protected int next(int bits) {
                throw new AssertionError("Unexpected random draw");
            }
        };
        Optional<UnderworldVeinStart> result = UnderworldVeinStart.tryOnce(resource, kind, offset, index, random, r -> {
            assertSame(random, r);
            trace.add("column");
            return column;
        }, this);
        if (queried != null) {
            assertSame(resource, queried.getResource());
            assertSame(kind, queried.getKind());
            assertEquals(offset, queried.getOffset());
            assertEquals(index, queried.getAttemptIndex());
        }
        return result;
    }

    @Override
    public Block blockAt(Attempt start) {
        trace.add("block");
        assertSame(column, start.getColumn());
        queried = start;
        return block;
    }

    @Override
    public boolean hasSupportBelow(Attempt start) {
        trace.add("support");
        assertSame(queried, start);
        return supported;
    }

    private void assertTrace(String... expected) {
        assertEquals(Arrays.asList(expected), trace);
    }

    private void assertStart(UnderworldVeinStart result, int budget, int y, int baseBlocks, boolean scaleByDepth) {
        assertSame(queried, result.getAttempt());
        assertEquals(budget, queried.getBudget());
        assertEquals(y, queried.getY());
        UnderworldVeinParameters parameters = result.getParameters();
        assertEquals(baseBlocks, parameters.getBaseBlocks());
        assertEquals(scaleByDepth, parameters.isDepthScalingEnabled());
    }
}
