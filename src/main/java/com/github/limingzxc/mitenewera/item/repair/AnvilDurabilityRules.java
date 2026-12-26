package com.github.limingzxc.mitenewera.item.repair;

/** Pure E04-05 rule calculation for continuous anvil durability and stage thresholds. */
public final class AnvilDurabilityRules {

    private static final long CAPACITY_PER_FACTOR = 1600L * 31L;

    public enum Status {
        READY,
        INVALID_FACTOR,
        CAPACITY_OVERFLOW,
        INVALID_DAMAGE
    }

    private AnvilDurabilityRules() {}

    public static Inspection inspect(int damage, int metallicDurabilityFactor) {
        if (metallicDurabilityFactor <= 0) {
            return new Inspection(Status.INVALID_FACTOR, damage, 0, 0, false);
        }

        long capacityLong = CAPACITY_PER_FACTOR * (long) metallicDurabilityFactor;
        if (capacityLong > Integer.MAX_VALUE) {
            return new Inspection(Status.CAPACITY_OVERFLOW, damage, 0, 0, false);
        }

        int capacity = (int) capacityLong;
        if (damage < 0 || damage > capacity) {
            return new Inspection(Status.INVALID_DAMAGE, damage, capacity, 0, false);
        }

        int stage;
        if ((long) damage == capacityLong) {
            stage = 3;
        } else if ((long) damage * 5L >= capacityLong * 4L) {
            stage = 2;
        } else if ((long) damage * 2L >= capacityLong) {
            stage = 1;
        } else {
            stage = 0;
        }
        return new Inspection(Status.READY, damage, capacity, stage, stage == 3);
    }

    public static final class Inspection {

        private final Status status;
        private final int damage;
        private final int capacity;
        private final int stage;
        private final boolean destroyed;

        private Inspection(Status status, int damage, int capacity, int stage, boolean destroyed) {
            this.status = status;
            this.damage = damage;
            this.capacity = capacity;
            this.stage = stage;
            this.destroyed = destroyed;
        }

        public Status getStatus() {
            return status;
        }

        public int getDamage() {
            return damage;
        }

        public int getCapacity() {
            return capacity;
        }

        public int getStage() {
            return stage;
        }

        public boolean isDestroyed() {
            return destroyed;
        }
    }
}
