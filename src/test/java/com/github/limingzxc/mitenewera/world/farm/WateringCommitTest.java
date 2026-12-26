package com.github.limingzxc.mitenewera.world.farm;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.farm.SoilCareRules.Plan;
import com.github.limingzxc.mitenewera.world.farm.SoilCareRules.WaterSource;

/** F02-09. Inject failures which cannot be triggered reliably by an ordinary WorldServer metadata write. */
public class WateringCommitTest {

    private static final int[] INITIAL = { 0, 1, 2, 3, 8, 9, 10, 11, 12 };

    private static Plan bucket(boolean nether) {
        return SoilCareRules.water((dx, dy, dz) -> INITIAL[index(dx, dz)], WaterSource.BUCKET, nether);
    }

    private static int index(int dx, int dz) {
        return (dx + 1) * 3 + dz + 1;
    }

    @Test
    public void appliesAllChangesAndPreservesFertilizer() {
        int[] plot = INITIAL.clone();
        assertTrue(SoilCareRules.applyWater(bucket(false), (dx, dz, metadata) -> {
            plot[index(dx, dz)] = metadata;
            return true;
        }));
        assertArrayEquals(new int[] { 7, 7, 7, 7, 15, 15, 15, 15, 15 }, plot);
    }

    @Test
    public void rejectedWriteRestoresEveryEarlierCellInReverseOrder() {
        for (int blocked = 0; blocked < INITIAL.length; ++blocked) {
            int[] plot = INITIAL.clone();
            List<Integer> writes = new ArrayList<>();
            int failure = blocked;
            assertFalse(SoilCareRules.applyWater(bucket(false), (dx, dz, metadata) -> {
                int cell = index(dx, dz);
                if (cell == failure) return false;
                writes.add(cell);
                plot[cell] = metadata;
                return true;
            }));
            assertArrayEquals(INITIAL, plot);
            assertEquals(2 * blocked, writes.size());
            for (int i = 0; i < blocked; i++) {
                assertEquals(
                    i,
                    writes.get(i)
                        .intValue());
                assertEquals(
                    i,
                    writes.get(writes.size() - 1 - i)
                        .intValue());
            }
        }
    }

    @Test
    public void exceptionRestoresEarlierCellsAndPropagates() {
        int[] plot = INITIAL.clone();
        assertThrows(
            UnsupportedOperationException.class,
            () -> SoilCareRules.applyWater(bucket(false), (dx, dz, value) -> {
                int cell = index(dx, dz);
                if (cell == 5) throw new UnsupportedOperationException();
                plot[cell] = value;
                return true;
            }));
        assertArrayEquals(INITIAL, plot);
    }

    @Test
    public void rollbackFailureIsVisibleAndOtherCellsStillRestore() {
        int[] plot = INITIAL.clone();
        assertThrows(IllegalStateException.class, () -> SoilCareRules.applyWater(bucket(false), (dx, dz, value) -> {
            int cell = index(dx, dz);
            if (cell == 3 || (cell == 2 && value == INITIAL[2])) return false;
            plot[cell] = value;
            return true;
        }));
        assertArrayEquals(new int[] { 0, 1, 7, 3, 8, 9, 10, 11, 12 }, plot);
    }

    @Test
    public void evaporationSucceedsWithoutWritesAndNonWateringPlansCannotCommit() {
        SoilCareRules.SoilWriter unexpected = (dx, dz, metadata) -> { throw new AssertionError("Unexpected write"); };
        assertTrue(SoilCareRules.applyWater(bucket(true), unexpected));
        Plan saturated = SoilCareRules.water((dx, dy, dz) -> 15, WaterSource.BUCKET, false);
        Plan manure = SoilCareRules.fertilizeWithManure((dx, dy, dz) -> 0);
        assertThrows(IllegalArgumentException.class, () -> SoilCareRules.applyWater(saturated, unexpected));
        assertThrows(IllegalArgumentException.class, () -> SoilCareRules.applyWater(manure, unexpected));
    }
}
