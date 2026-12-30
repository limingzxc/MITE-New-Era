package com.github.limingzxc.mitenewera.livestock;

import java.util.List;

import com.github.limingzxc.mitenewera.livestock.CowWellnessCycleRules.Environment;
import com.github.limingzxc.mitenewera.livestock.CowWellnessCycleRules.RandomSource;
import com.github.limingzxc.mitenewera.livestock.CowWellnessCycleRules.Result;
import com.github.limingzxc.mitenewera.livestock.CowWellnessCycleRules.State;
import com.github.limingzxc.mitenewera.livestock.LivestockWaterRules.Source;

/** G03-41. Environment observed for one cow at a single wellness checkpoint. */
public final class CowWaterCycle {

    private final Environment environment;

    /** Offsets are relative to the cow. Both bottom face flags describe the block directly above this cell. */
    public static final class Cell {

        private final int dx;
        private final int dy;
        private final int dz;
        private final boolean flatBottomAbove;
        private final boolean solidBottomAbove;
        private final Source source;
        private final double cauldronTopY;

        public Cell(int dx, int dy, int dz, boolean flatBottomAbove, boolean solidBottomAbove, Source source,
            double cauldronTopY) {
            this.dx = dx;
            this.dy = dy;
            this.dz = dz;
            this.flatBottomAbove = flatBottomAbove;
            this.solidBottomAbove = solidBottomAbove;
            this.source = source;
            this.cauldronTopY = cauldronTopY;
        }

        private boolean isDrinkable(double height, double eyeY) {
            return LivestockWaterRules
                .isDrinkable(dx, dy, dz, height, flatBottomAbove, solidBottomAbove, source, cauldronTopY, eyeY);
        }
    }

    /** All cauldron tops and the cow's eye Y share an origin. The list is consumed here and never retained. */
    public CowWaterCycle(double height, double eyeY, List<Cell> cells, boolean foodAvailable, boolean raining,
        boolean crowded) {
        boolean waterAvailable = cells.stream()
            .anyMatch(cell -> cell.isDrinkable(height, eyeY));
        environment = new Environment(foodAvailable, waterAvailable, raining, crowded);
    }

    public Result step(State state, boolean serverSide, boolean cycleDue, RandomSource random) {
        return CowWellnessCycleRules.step(state, environment, serverSide, cycleDue, random);
    }
}
