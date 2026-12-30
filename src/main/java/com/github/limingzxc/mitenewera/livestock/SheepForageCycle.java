package com.github.limingzxc.mitenewera.livestock;

import java.util.List;
import java.util.function.IntUnaryOperator;

import com.github.limingzxc.mitenewera.livestock.LivestockWellnessCycle.Environment;
import com.github.limingzxc.mitenewera.livestock.SheepWellnessCycleRules.Result;

/** ADV-017 observations for one sheep at a due server-side wellness checkpoint. */
public final class SheepForageCycle {

    private final Environment environment;

    /** One observed block at an integer offset from this sheep. */
    public static final class Cell {

        private final int dx;
        private final int dy;
        private final int dz;
        private final LivestockForageBlock block;

        public Cell(int dx, int dy, int dz, LivestockForageBlock block) {
            this.dx = dx;
            this.dy = dy;
            this.dz = dz;
            this.block = block;
        }

        private boolean isFood(double height) {
            return block.isFoodFor(LivestockBreedingRules.SHEEP, height, dx, dy, dz);
        }
    }

    public SheepForageCycle(double height, List<Cell> cells, boolean waterAvailable, boolean raining, boolean crowded) {
        boolean foodAvailable = cells.stream()
            .anyMatch(cell -> cell.isFood(height));
        environment = new Environment(foodAvailable, waterAvailable, raining, crowded);
    }

    public Result step(LivestockWellness before, int production, boolean child, IntUnaryOperator nextInt) {
        return SheepWellnessCycleRules.step(before, production, child, environment, nextInt);
    }
}
