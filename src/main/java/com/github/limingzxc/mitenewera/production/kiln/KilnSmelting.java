package com.github.limingzxc.mitenewera.production.kiln;

/** SMELT-001..003. Fuel in the slot and fuel already burning are independent. */
final class KilnSmelting {

    static final FurnaceBody BODY = FurnaceBody.COBBLESTONE;
    static final int COAL_TICKS = FurnaceFuel.COAL.burnTicks;
    static final int COOK_TICKS = 200;
    // The trial kiln reserves the same eight output spaces for each supported product.
    static final int OUTPUT_LIMIT = 8;

    enum Product {
        INGOT,
        SANDSTONE,
        GLASS,
        BRICK
    }

    enum Input {

        COPPER(2, 1, Product.INGOT),
        SAND(1, 4, Product.SANDSTONE),
        SANDSTONE(2, 1, Product.GLASS),
        CLAY(1, 1, Product.BRICK);

        final int minimumHeat;
        final int cost;
        private final Product product;

        Input(int minimumHeat, int cost, Product product) {
            this.minimumHeat = minimumHeat;
            this.cost = cost;
            this.product = product;
        }

        Product result(int temperature) {
            return this == SAND && temperature >= 2 ? Product.GLASS : product;
        }
    }

    Input input = Input.COPPER;
    Product output = Product.INGOT;
    int fuelHeat = 2;
    int inputCount;
    int fuelCount;
    int outputCount;
    int burn;
    int duration;
    int heat;
    int cook;

    boolean canSmelt(int temperature) {
        return BODY.canProcess(temperature, input.minimumHeat) && inputCount >= input.cost
            && outputCount < OUTPUT_LIMIT
            && (outputCount == 0 || output == input.result(temperature));
    }

    void changeInput(Input type, int count) {
        if (input != type || count < type.cost) cook = 0;
        input = type;
        inputCount = count;
    }

    /** The last tick can refuel through a blocked front. Resolve the product at completion. */
    void tick(boolean blocked) {
        if (blocked && burn != 1) {
            burn = heat = cook = 0;
            return;
        }
        if (burn > 0) burn--;
        else heat = 0;

        if (burn == 0 && fuelCount > 0 && canSmelt(fuelHeat)) {
            fuelCount--;
            duration = burn = fuelHeat == FurnaceFuel.CHARCOAL.heat ? FurnaceFuel.CHARCOAL.burnTicks : COAL_TICKS;
            heat = fuelHeat;
        }
        if (burn == 0 || !canSmelt(heat)) {
            cook = 0;
        } else if (++cook == COOK_TICKS) {
            int made = input == Input.CLAY ? Math.min(4, Math.min(inputCount, OUTPUT_LIMIT - outputCount)) : 1;
            inputCount -= input.cost * made;
            output = input.result(heat);
            outputCount += made;
            cook = 0;
        }
    }

    void validate(int inputLimit, int fuelLimit) {
        if (inputCount < 0 || inputCount > inputLimit
            || fuelCount < 0
            || fuelCount > fuelLimit
            || BODY.fuel(fuelHeat, false) != FurnaceBody.FuelDecision.ACCEPT
            || outputCount < 0
            || outputCount > OUTPUT_LIMIT) {
            throw new IllegalArgumentException("Invalid kiln contents");
        }
        if (duration != 0 && duration != COAL_TICKS || burn < 0
            || burn > duration
            || heat != 0 && BODY.fuel(heat, false) != FurnaceBody.FuelDecision.ACCEPT
            || burn > 0 && heat == 0
            || duration == 0 && heat != 0
            || cook < 0
            || cook >= COOK_TICKS
            || cook > 0 && (burn == 0 || !canSmelt(heat))) {
            throw new IllegalArgumentException("Invalid kiln progress");
        }
    }
}
