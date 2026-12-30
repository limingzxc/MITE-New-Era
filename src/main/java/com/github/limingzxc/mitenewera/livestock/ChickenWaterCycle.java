package com.github.limingzxc.mitenewera.livestock;

import java.util.List;
import java.util.Optional;

import com.github.limingzxc.mitenewera.livestock.ChickenProduceRules.RandomSource;
import com.github.limingzxc.mitenewera.livestock.ChickenWellnessCycleRules.Result;
import com.github.limingzxc.mitenewera.livestock.LivestockWaterRules.Source;
import com.github.limingzxc.mitenewera.livestock.LivestockWellnessCycle.Environment;

/** Observed environment for one chicken's ADV-016 checkpoint. */
public final class ChickenWaterCycle {

    private final Environment environment;

    /** Offsets are relative to the chicken. Both face flags refer to the block immediately above the source. */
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

    /** Eye and cauldron top Y share an origin. Only the availability of water is retained from the cells. */
    public ChickenWaterCycle(double height, double eyeY, List<Cell> cells, boolean foodAvailable, boolean raining,
        boolean crowded) {
        boolean waterAvailable = cells.stream()
            .anyMatch(cell -> cell.isDrinkable(height, eyeY));
        environment = new Environment(foodAvailable, waterAvailable, raining, crowded);
    }

    /** Empty outside a due server checkpoint. The caller then keeps both wellness and production unchanged. */
    public Optional<Result> step(boolean serverSide, boolean cycleDue, LivestockWellness before, int production,
        boolean child, boolean featherInventoryFull, RandomSource random) {
        if (!serverSide || !cycleDue) {
            return Optional.empty();
        }
        return Optional
            .of(ChickenWellnessCycleRules.step(before, production, child, environment, featherInventoryFull, random));
    }
}
