package com.github.limingzxc.mitenewera.production.kiln;

/** SMELT-001. Slot admission and the ability to fire an admitted recipe are separate decisions. */
public enum FurnaceBody {

    CLAY(1, false),
    HARDENED_CLAY(1, true),
    SANDSTONE(1, true),
    COBBLESTONE(2, true),
    OBSIDIAN(3, true),
    NETHERRACK(4, true);

    public enum FuelDecision {
        NOT_FUEL,
        TOO_LARGE,
        TOO_HOT,
        ACCEPT
    }

    private final int maxHeat;
    private final boolean acceptsLarge;

    FurnaceBody(int maxHeat, boolean acceptsLarge) {
        this.maxHeat = maxHeat;
        this.acceptsLarge = acceptsLarge;
    }

    public boolean acceptsInput(boolean hasRecipe, boolean large) {
        return hasRecipe && (!large || acceptsLarge);
    }

    public FuelDecision fuel(int heat, boolean large) {
        if (heat <= 0) return FuelDecision.NOT_FUEL;
        if (large && !acceptsLarge) return FuelDecision.TOO_LARGE;
        return heat > maxHeat ? FuelDecision.TOO_HOT : FuelDecision.ACCEPT;
    }

    /** Both arguments are actual heat levels, independent of burn duration or the prospective next fuel. */
    public boolean canProcess(int burningHeat, int minimumHeat) {
        return minimumHeat > 0 && burningHeat >= minimumHeat && burningHeat <= maxHeat;
    }
}
