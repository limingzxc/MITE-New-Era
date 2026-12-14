package com.github.limingzxc.mitenewera.world.ore;

import static com.github.limingzxc.mitenewera.world.ore.UnderworldOreHeight.Kind.ADAMANTIUM;
import static com.github.limingzxc.mitenewera.world.ore.UnderworldOreHeight.Kind.OTHER_ORE;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Random;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.ore.OreAttemptRules.Resource;
import com.github.limingzxc.mitenewera.world.ore.UnderworldOreAttemptFlow.Attempt;
import com.github.limingzxc.mitenewera.world.ore.UnderworldOreAttemptFlow.Column;

/** G04-13. Covers one underground budget attempt through column selection and starting height. */
public class UnderworldOreAttemptFlowTest {

    @Test
    public void missingUnderworldBudgetStopsBeforeAnyRandomDraw() {
        ScriptedRandom random = new ScriptedRandom();
        ColumnPickerProbe picker = new ColumnPickerProbe(random);

        Optional<Attempt> result = UnderworldOreAttemptFlow.tryOnce(Resource.DIRT, OTHER_ORE, 120, 0, random, picker);

        assertFalse(result.isPresent());
        assertEquals(Arrays.asList(), random.bounds);
        assertEquals(0, picker.calls);
    }

    @Test
    public void exhaustedBudgetStopsBeforeTheGate() {
        ScriptedRandom random = new ScriptedRandom(0);
        ColumnPickerProbe picker = new ColumnPickerProbe(random);

        Optional<Attempt> result = UnderworldOreAttemptFlow
            .tryOnce(Resource.ADAMANTIUM, ADAMANTIUM, 0, 5, random, picker);

        assertFalse(result.isPresent());
        assertEquals(Arrays.asList(), random.bounds);
        assertEquals(0, picker.calls);
    }

    @Test
    public void gateMissStopsBeforeColumnAndHeight() {
        ScriptedRandom random = new ScriptedRandom(1);
        ColumnPickerProbe picker = new ColumnPickerProbe(random);

        Optional<Attempt> result = UnderworldOreAttemptFlow.tryOnce(Resource.COPPER, OTHER_ORE, 120, 0, random, picker);

        assertFalse(result.isPresent());
        assertEquals(Arrays.asList(10), random.bounds);
        assertEquals(0, picker.calls);
    }

    @Test
    public void zeroOffsetFlowUsesTheFullHeightColumnPath() {
        ScriptedRandom random = new ScriptedRandom(0, 4, 5, 255);
        ColumnPickerProbe picker = new ColumnPickerProbe(random);

        Attempt attempt = UnderworldOreAttemptFlow.tryOnce(Resource.IRON, OTHER_ORE, 0, 0, random, picker)
            .get();

        assertEquals(Arrays.asList(10, 16, 16, 256), random.bounds);
        assertEquals(255, attempt.getY());
        assertEquals(0, attempt.getOffset());
    }

    @Test
    public void hitSelectsColumnBeforeSamplingHeightAndKeepsOffsetSingle() {
        ScriptedRandom random = new ScriptedRandom(0, 3, 7, 17);
        ColumnPickerProbe picker = new ColumnPickerProbe(random);

        Attempt attempt = UnderworldOreAttemptFlow.tryOnce(Resource.ADAMANTIUM, ADAMANTIUM, 120, 4, random, picker)
            .get();

        assertEquals(Arrays.asList(10, 16, 16, 136), random.bounds);
        assertEquals(1, picker.calls);
        assertEquals(
            3,
            attempt.getColumn()
                .getX());
        assertEquals(
            7,
            attempt.getColumn()
                .getZ());
        assertEquals(17, attempt.getY());
        assertEquals(120, attempt.getOffset());
        assertEquals(80, attempt.getBudget());
        assertEquals(4, attempt.getAttemptIndex());
    }

    @Test
    public void ordinaryOreUsesBranchThenHeightAfterTheSelectedColumn() {
        ScriptedRandom random = new ScriptedRandom(0, 2, 9, 0, 23);
        ColumnPickerProbe picker = new ColumnPickerProbe(random);

        Attempt attempt = UnderworldOreAttemptFlow.tryOnce(Resource.IRON, OTHER_ORE, 120, 0, random, picker)
            .get();

        assertEquals(Arrays.asList(10, 16, 16, 4, 136), random.bounds);
        assertEquals(23, attempt.getY());
        assertEquals(
            2,
            attempt.getColumn()
                .getX());
        assertEquals(
            9,
            attempt.getColumn()
                .getZ());
    }

    @Test
    public void invalidInputsFailBeforeAColumnIsSelected() {
        ScriptedRandom random = new ScriptedRandom(0);
        ColumnPickerProbe picker = new ColumnPickerProbe(random);

        assertThrows(
            IllegalArgumentException.class,
            () -> UnderworldOreAttemptFlow.tryOnce(Resource.IRON, OTHER_ORE, 241, 0, random, picker));
        assertEquals(Arrays.asList(), random.bounds);
        assertEquals(0, picker.calls);
        assertThrows(
            IllegalArgumentException.class,
            () -> UnderworldOreAttemptFlow.tryOnce(Resource.IRON, OTHER_ORE, 120, -1, random, picker));
    }

    @Test
    public void nullColumnIsRejectedAfterTheGateWithoutProducingAStart() {
        ScriptedRandom random = new ScriptedRandom(0);
        assertThrows(
            NullPointerException.class,
            () -> UnderworldOreAttemptFlow.tryOnce(Resource.IRON, OTHER_ORE, 120, 0, random, ignored -> null));
        assertEquals(Arrays.asList(10), random.bounds);
    }

    @Test
    public void resultRetainsTheExistingResourceAndKindFacts() {
        ScriptedRandom random = new ScriptedRandom(0, 1, 2, 135);
        ColumnPickerProbe picker = new ColumnPickerProbe(random);
        Attempt attempt = UnderworldOreAttemptFlow.tryOnce(Resource.ADAMANTIUM, ADAMANTIUM, 120, 79, random, picker)
            .get();

        assertSame(Resource.ADAMANTIUM, attempt.getResource());
        assertSame(ADAMANTIUM, attempt.getKind());
        assertEquals(135, attempt.getY());
        assertTrue(attempt.getColumn() != null);
    }

    private static final class ColumnPickerProbe implements UnderworldOreAttemptFlow.ColumnPicker {

        private final Random random;
        private int calls;

        private ColumnPickerProbe(Random random) {
            this.random = random;
        }

        @Override
        public Column select(Random source) {
            assertSame(random, source);
            calls++;
            return new Column(source.nextInt(16), source.nextInt(16));
        }
    }

    private static final class ScriptedRandom extends Random {

        private static final long serialVersionUID = 1L;
        private final int[] values;
        private final List<Integer> bounds = new ArrayList<>();
        private int index;

        private ScriptedRandom(int... values) {
            this.values = values;
        }

        @Override
        public int nextInt(int bound) {
            bounds.add(bound);
            if (index >= values.length) throw new AssertionError("Unexpected random draw");
            return values[index++];
        }

        @Override
        protected int next(int bits) {
            throw new AssertionError("Unexpected random draw");
        }
    }
}
