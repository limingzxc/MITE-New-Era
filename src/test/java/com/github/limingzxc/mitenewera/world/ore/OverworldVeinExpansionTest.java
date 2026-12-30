package com.github.limingzxc.mitenewera.world.ore;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.ore.OreAttemptRules.Resource;
import com.github.limingzxc.mitenewera.world.ore.OverworldOreStart.Column;
import com.github.limingzxc.mitenewera.world.ore.OverworldVeinExpansion.Axis;

/** F06-07 / WORLD-017. Only the position comes from F06-03. All budgets and directions are supplied. */
public class OverworldVeinExpansionTest {

    private static final String START = "3,24,11";

    @Test
    public void oneBlockStopsAtTheStartWithoutChoosingADirection() {
        Grid grid = new Grid(START, "4,24,11");
        assertEquals(1, grow(grid, 1));
        assertEquals(Arrays.asList(START), grid.attempts);
        assertEquals(Arrays.asList(START), grid.placed);
    }

    @Test
    public void blockedNeighborsLeaveOnlyTheStartAfterSixteenAttempts() {
        Grid grid = new Grid(START);
        String[] steps = Arrays.copyOf(new String[] { "+X", "-X", "+Y", "-Y", "+Z", "-Z" }, 16);
        Arrays.fill(steps, 6, 16, "+X");
        assertEquals(1, grow(grid, 6, steps));
        assertEquals(Arrays.asList(START), grid.placed);
        assertEquals(17, grid.attempts.size());
        assertEquals(
            Arrays.asList(START, "4,24,11", "2,24,11", "3,25,11", "3,23,11", "3,24,12", "3,24,10"),
            grid.attempts.subList(0, 7));
    }

    @Test
    public void recursiveTurnsShareTheBudgetAndRevisitsDoNotCostBlocks() {
        Grid grid = new Grid(START, "4,24,11", "4,23,11", "4,23,12", "4,23,13");
        assertEquals(4, grow(grid, 4, "+X", "-X", "-Y", "+Z"));
        assertEquals(Arrays.asList(START, "4,24,11", START, "4,23,11", "4,23,12"), grid.attempts);
        assertEquals(Arrays.asList(START, "4,24,11", "4,23,11", "4,23,12"), grid.placed);
    }

    @Test
    public void rejectsNonpositiveTargetsBeforeTouchingTheGrid() {
        Grid grid = new Grid(START);
        assertThrows(IllegalArgumentException.class, () -> grow(grid, 0));
        assertThrows(IllegalArgumentException.class, () -> grow(grid, -1));
        assertTrue(grid.attempts.isEmpty());
    }

    @Test
    public void sixteenthAttemptCanSucceedAtBothStartAndChild() {
        Grid grid = new Grid(START, "4,24,11", "4,25,11");
        String[] steps = new String[32];
        Arrays.fill(steps, "-Z");
        steps[15] = "+X";
        steps[31] = "+Y";
        assertEquals(3, grow(grid, 3, steps));
        assertEquals(33, grid.attempts.size());
        assertEquals(Arrays.asList(START, "4,24,11", "4,25,11"), grid.placed);
    }

    @Test
    public void parentSpendsOnlyTheBudgetLeftByADeadEnd() {
        Grid grid = new Grid(START, "4,24,11", "3,24,10", "3,23,10", "3,22,10");
        String[] steps = new String[19];
        steps[0] = "+X";
        Arrays.fill(steps, 1, 17, "-X");
        steps[17] = "-Z";
        steps[18] = "-Y";
        assertEquals(4, grow(grid, 4, steps));
        assertEquals(Arrays.asList(START, "4,24,11", "3,24,10", "3,23,10"), grid.placed);
    }

    @Test
    public void returningFromAChildDoesNotResetTheParentAttemptLimit() {
        Grid grid = new Grid(START, "4,24,11", "3,24,10");
        String[] steps = new String[32];
        Arrays.fill(steps, "+Y");
        steps[0] = "+X";
        assertEquals(2, grow(grid, 3, steps));
        assertEquals(33, grid.attempts.size());
        assertEquals("4,25,11", grid.attempts.get(17));
        assertEquals("3,25,11", grid.attempts.get(18));
        assertEquals(Arrays.asList(START, "4,24,11"), grid.placed);
    }

    @Test
    public void aStraightVeinCanUseTheFullThirtyTwoBlockTarget() {
        String[] cells = new String[33];
        for (int i = 0; i < cells.length; i++) {
            cells[i] = "3,24," + (11 - i);
        }
        Grid grid = new Grid(cells);
        String[] steps = new String[31];
        Arrays.fill(steps, "-Z");
        assertEquals(32, grow(grid, 32, steps));
        assertEquals(
            Arrays.asList(cells)
                .subList(0, 32),
            grid.placed);
    }

    private static int grow(Grid grid, int target, String... steps) {
        OverworldOreStart start = OverworldOreStart
            .attempt(Resource.LAPIS_LAZULI, new Random(0), () -> new Column(3, 11), () -> .5)
            .get();
        Script script = new Script(steps);
        int count = OverworldVeinExpansion.grow(start, target, grid, script);
        assertEquals(steps.length, script.axes);
        assertEquals(steps.length, script.signs);
        assertEquals(grid.placed.size(), count);
        return count;
    }

    private static final class Grid implements OverworldVeinExpansion.Grid {

        private final Set<String> replaceable;
        private final List<String> attempts = new ArrayList<>();
        private final List<String> placed = new ArrayList<>();

        private Grid(String... replaceable) {
            this.replaceable = new HashSet<>(Arrays.asList(replaceable));
        }

        @Override
        public boolean tryPlace(int x, int y, int z) {
            String cell = x + "," + y + "," + z;
            attempts.add(cell);
            if (!replaceable.remove(cell)) return false;
            placed.add(cell);
            return true;
        }
    }

    private static final class Script implements OverworldVeinExpansion.Directions {

        private final String[] steps;
        private int axes;
        private int signs;

        private Script(String[] steps) {
            this.steps = steps;
        }

        @Override
        public Axis nextAxis() {
            return Axis.valueOf(steps[axes++].substring(1));
        }

        @Override
        public boolean nextPositive() {
            return steps[signs++].charAt(0) == '+';
        }
    }
}
