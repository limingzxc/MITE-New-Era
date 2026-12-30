package com.github.limingzxc.mitenewera.brewing;

/** ADV-005. Each call returns the state to use for the next tick of one batch. */
public final class BrewingTimer {

    public static final int DURATION = 400;

    public enum Status {
        IDLE,
        BREWING,
        CANCELLED,
        COMPLETED
    }

    /** Slot 3 supplies the item ID and validity. Each bottle flag includes a possible change to splash. */
    public static final class Inputs {

        private final int ingredientId;
        private final boolean canBrew;

        public Inputs(int ingredientId, boolean validIngredient, boolean bottle0, boolean bottle1, boolean bottle2) {
            this.ingredientId = ingredientId;
            this.canBrew = validIngredient && (bottle0 || bottle1 || bottle2);
        }
    }

    private final int ingredientId;
    private final int remainingTicks;
    private final Status status;

    private BrewingTimer(int ingredientId, int remainingTicks, Status status) {
        this.ingredientId = ingredientId;
        this.remainingTicks = remainingTicks;
        this.status = status;
    }

    public static BrewingTimer start(Inputs inputs) {
        return inputs.canBrew ? new BrewingTimer(inputs.ingredientId, DURATION, Status.BREWING)
            : new BrewingTimer(inputs.ingredientId, 0, Status.IDLE);
    }

    /** Check fresh inputs even on the last tick. Completion and cancellation are one-step signals. */
    public BrewingTimer tick(Inputs current) {
        if (status == Status.IDLE) return this;
        if (status != Status.BREWING) return new BrewingTimer(ingredientId, 0, Status.IDLE);
        if (!current.canBrew || current.ingredientId != ingredientId) {
            return new BrewingTimer(ingredientId, 0, Status.CANCELLED);
        }
        Status next = remainingTicks == 1 ? Status.COMPLETED : Status.BREWING;
        return new BrewingTimer(ingredientId, remainingTicks - 1, next);
    }

    public int getRemainingTicks() {
        return remainingTicks;
    }

    public Status getStatus() {
        return status;
    }
}
