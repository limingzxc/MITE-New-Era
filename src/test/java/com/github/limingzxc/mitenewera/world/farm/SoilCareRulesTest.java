package com.github.limingzxc.mitenewera.world.farm;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.farm.SoilCareRules.Change;
import com.github.limingzxc.mitenewera.world.farm.SoilCareRules.Field;
import com.github.limingzxc.mitenewera.world.farm.SoilCareRules.Outcome;
import com.github.limingzxc.mitenewera.world.farm.SoilCareRules.Plan;
import com.github.limingzxc.mitenewera.world.farm.SoilCareRules.WaterSource;

public class SoilCareRulesTest {

    @Test
    public void bowlAndBottleOnlyChangeTheCenterAndPreserveFertilizer() {
        for (WaterSource source : new WaterSource[] { WaterSource.BOWL, WaterSource.BOTTLE }) {
            for (int soil = 0; soil < 16; soil++) {
                Plan plan = SoilCareRules.water(center(soil), source, false);
                if (soil == 7 || soil == 15) {
                    empty(plan, Outcome.NO_MOISTURE_CHANGE);
                } else {
                    single(plan, Outcome.WATERED, soil, soil < 8 ? 7 : 15);
                }
            }
        }
    }

    @Test
    public void bucketVisitsExactlyNineSameLevelCellsIncludingCornersAndSkipsSaturatedOrMissingSoil() {
        int[][] soil = { { 0, 7, 6 }, { 8, 15, -1 }, { 9, -1, 14 } };
        boolean[][] visited = new boolean[3][3];
        Field field = (dx, dy, dz) -> {
            assertEquals(0, dy);
            assertTrue(Math.abs(dx) <= 1 && Math.abs(dz) <= 1);
            assertFalse(visited[dx + 1][dz + 1]);
            visited[dx + 1][dz + 1] = true;
            return soil[dx + 1][dz + 1];
        };

        Plan plan = SoilCareRules.water(field, WaterSource.BUCKET, false);
        assertEquals(Outcome.WATERED, plan.outcome);
        assertEquals(5, plan.changes.size());
        boolean[][] changed = new boolean[3][3];
        for (Change change : plan.changes) {
            int x = change.dx + 1;
            int z = change.dz + 1;
            assertEquals(0, change.dy);
            assertFalse(changed[x][z]);
            changed[x][z] = true;
            assertEquals(soil[x][z], change.before);
            assertEquals(soil[x][z] < 8 ? 7 : 15, change.after);
        }
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) {
                assertTrue(visited[x][z]);
                int before = soil[x][z];
                assertEquals(before != -1 && before != 7 && before != 15, changed[x][z]);
            }
        }
    }

    @Test
    public void bucketPlanIsIndependentOfFutureReadsAndCannotBeEdited() {
        int[] soil = { 9 };
        Field field = (dx, dy, dz) -> soil[0];
        Plan plan = SoilCareRules.water(field, WaterSource.BUCKET, false);
        soil[0] = 15;
        empty(SoilCareRules.water(field, WaterSource.BUCKET, false), Outcome.NO_MOISTURE_CHANGE);
        assertEquals(9, plan.changes.size());
        for (Change change : plan.changes) {
            assertEquals(9, change.before);
            assertEquals(15, change.after);
        }
        assertThrows(UnsupportedOperationException.class, plan.changes::clear);
    }

    @Test
    public void netherEvaporatesEachUsableSourceWithoutReadingOrChangingNeighbors() {
        for (WaterSource source : new WaterSource[] { WaterSource.BOWL, WaterSource.BOTTLE, WaterSource.BUCKET }) {
            empty(SoilCareRules.water(center(0), source, true), Outcome.EVAPORATED);
            empty(SoilCareRules.water(center(15), source, true), Outcome.EVAPORATED);
        }
    }

    @Test
    public void manureOnlySetsTheFertilizerBitOnceAtEveryMoistureLevel() {
        for (int soil = 0; soil <= 7; soil++) {
            Plan plan = SoilCareRules.fertilizeWithManure(center(soil));
            single(plan, Outcome.FERTILIZED, soil, soil + 8);
            empty(SoilCareRules.fertilizeWithManure(center(soil + 8)), Outcome.ALREADY_FERTILIZED);
        }
    }

    @Test
    public void absentSourceAndNonFarmlandCannotStartWateringOrEvaporation() {
        for (boolean nether : new boolean[] { false, true }) {
            empty(SoilCareRules.water(center(1), WaterSource.NONE, nether), Outcome.NO_USABLE_WATER);
            empty(SoilCareRules.water(center(-1), WaterSource.BUCKET, nether), Outcome.INVALID_SOIL);
        }
        empty(SoilCareRules.fertilizeWithManure(center(-1)), Outcome.INVALID_SOIL);
    }

    @Test
    public void malformedMetadataIsRejectedInsteadOfSilentlyChangingOtherCells() {
        for (int bad : new int[] { -2, 16 }) {
            Field invalidCorner = (dx, dy, dz) -> dx == 1 && dz == 1 ? bad : 0;
            assertThrows(
                IllegalArgumentException.class,
                () -> SoilCareRules.water(invalidCorner, WaterSource.BUCKET, false));
            assertThrows(
                IllegalArgumentException.class,
                () -> SoilCareRules.water(center(bad), WaterSource.BOWL, true));
            assertThrows(IllegalArgumentException.class, () -> SoilCareRules.fertilizeWithManure(center(bad)));
        }
    }

    private static Field center(int soil) {
        return (dx, dy, dz) -> {
            assertEquals(0, dx);
            assertEquals(0, dy);
            assertEquals(0, dz);
            return soil;
        };
    }

    private static void empty(Plan plan, Outcome expected) {
        assertEquals(expected, plan.outcome);
        assertTrue(plan.changes.isEmpty());
    }

    private static void single(Plan plan, Outcome expected, int before, int after) {
        assertEquals(expected, plan.outcome);
        assertEquals(1, plan.changes.size());
        Change change = plan.changes.get(0);
        assertEquals(0, change.dx);
        assertEquals(0, change.dy);
        assertEquals(0, change.dz);
        assertEquals(before, change.before);
        assertEquals(after, change.after);
    }
}
