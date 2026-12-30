package com.github.limingzxc.mitenewera.brewing;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToDoubleFunction;

/** ADV-007 range selection after a server-side splash bottle collision. */
public final class SplashCandidateQuery {

    private static final double HORIZONTAL = 4.0;
    private static final double VERTICAL = 2.0;
    private static final double MAX_DISTANCE_SQUARED = 16.0;

    private SplashCandidateQuery() {}

    /** The caller determines which living objects are in the supplied search box. */
    @FunctionalInterface
    public interface LivingQuery<T> {

        Iterable<T> findLiving(Box searchBox);
    }

    /**
     * Queries once around the bottle and returns the original objects within range.
     * The caller supplies squared distances to the bottle. Effect eligibility is a separate step.
     *
     * @throws IllegalArgumentException if a squared distance is negative or non-finite
     */
    public static <T> List<T> collect(Box bottle, LivingQuery<T> query, ToDoubleFunction<T> distanceSquaredToBottle) {
        Box search = new Box(
            bottle.minX - HORIZONTAL,
            bottle.minY - VERTICAL,
            bottle.minZ - HORIZONTAL,
            bottle.maxX + HORIZONTAL,
            bottle.maxY + VERTICAL,
            bottle.maxZ + HORIZONTAL);
        List<T> candidates = new ArrayList<>();
        for (T living : query.findLiving(search)) {
            double squared = distanceSquaredToBottle.applyAsDouble(living);
            if (!Double.isFinite(squared) || squared < 0.0) {
                throw new IllegalArgumentException("Squared distance must be finite and non-negative");
            }
            if (squared < MAX_DISTANCE_SQUARED) {
                candidates.add(living);
            }
        }
        return candidates;
    }

    public static final class Box {

        public final double minX;
        public final double minY;
        public final double minZ;
        public final double maxX;
        public final double maxY;
        public final double maxZ;

        public Box(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
            this.minX = minX;
            this.minY = minY;
            this.minZ = minZ;
            this.maxX = maxX;
            this.maxY = maxY;
            this.maxZ = maxZ;
        }
    }
}
