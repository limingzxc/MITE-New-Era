package com.github.limingzxc.mitenewera.production.kiln;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

import com.github.limingzxc.mitenewera.production.kiln.KilnSmelting.Input;
import com.github.limingzxc.mitenewera.production.kiln.KilnSmelting.Product;

public class KilnBatchTest {

    @Test
    public void sandNeedsFourAndFinishesAtTheActualHeat() {
        for (int heat = 1; heat <= 2; heat++) {
            for (int amount = 0; amount <= 9; amount++) {
                KilnSmelting kiln = load(Input.SAND, amount, heat);
                tick(kiln, 199);
                assertEquals(0, kiln.outputCount);
                assertEquals(amount < 4 ? 0 : 199, kiln.cook);
                tick(kiln, 201);
                assertEquals(amount / 4, kiln.outputCount);
                assertEquals(amount % 4, kiln.inputCount);
                assertEquals(amount < 4 ? 1 : 0, kiln.fuelCount);
                if (amount >= 4) assertEquals(heat == 1 ? Product.SANDSTONE : Product.GLASS, kiln.output);
            }
        }
    }

    @Test
    public void clayBatchRespectsBothRemainingSpaceAndStock() {
        for (int heat = 1; heat <= 2; heat++) {
            for (int stock = 0; stock <= 10; stock++) {
                for (int space = 0; space <= 8; space++) {
                    KilnSmelting kiln = load(Input.CLAY, stock, heat);
                    kiln.output = Product.BRICK;
                    kiln.outputCount = 8 - space;
                    tick(kiln, 199);
                    assertEquals(stock, kiln.inputCount);
                    assertEquals(8 - space, kiln.outputCount);
                    kiln.tick(false);
                    int made = Math.min(Math.min(space, stock), 4);
                    assertEquals(Product.BRICK, kiln.output);
                    assertEquals(stock - made, kiln.inputCount);
                    assertEquals(8 - space + made, kiln.outputCount);
                    assertEquals(made > 0 ? 0 : 1, kiln.fuelCount);
                    assertEquals(0, kiln.cook);
                }
            }
        }
    }

    @Test
    public void copperAndSandstoneDoNotWasteCharcoal() {
        for (Input input : new Input[] { Input.COPPER, Input.SANDSTONE }) {
            KilnSmelting kiln = load(input, 1, 1);
            tick(kiln, 200);
            assertEquals(0, kiln.burn);
            assertEquals(1, kiln.fuelCount);
            assertEquals(1, kiln.inputCount);
            kiln.fuelHeat = 2;
            tick(kiln, 200);
            assertEquals(1, kiln.outputCount);
            assertEquals(input == Input.COPPER ? Product.INGOT : Product.GLASS, kiln.output);
        }
    }

    @Test
    public void conflictingOutputStopsIgnitionAndBlocksRefuelOnLastTick() {
        KilnSmelting kiln = load(Input.SAND, 8, 1);
        kiln.output = Product.GLASS;
        kiln.outputCount = 1;
        tick(kiln, 200);
        assertEquals(1, kiln.fuelCount);
        assertEquals(0, kiln.cook);
        kiln.fuelHeat = 2;
        tick(kiln, 199);
        kiln.burn = 1;
        kiln.fuelCount = 1;
        kiln.fuelHeat = 1;
        kiln.tick(true);
        assertEquals(0, kiln.cook);
        assertEquals(0, kiln.burn);
        assertEquals(1, kiln.fuelCount);
        assertEquals(8, kiln.inputCount);
        assertEquals(1, kiln.outputCount);
        assertEquals(Product.GLASS, kiln.output);
    }

    @Test
    public void lastTickRefuelChangesProductIfDestinationIsEmpty() {
        KilnSmelting kiln = load(Input.SAND, 4, 1);
        tick(kiln, 199);
        kiln.burn = 1;
        kiln.fuelHeat = 2;
        kiln.fuelCount = 1;
        kiln.tick(true);
        assertEquals(1600, kiln.burn);
        assertEquals(Product.GLASS, kiln.output);
        assertEquals(1, kiln.outputCount);
        assertEquals(0, kiln.inputCount);
    }

    @Test
    public void changingMaterialOrRemovingTheFourthSandCancelsProgress() {
        KilnSmelting kiln = load(Input.SAND, 5, 1);
        tick(kiln, 199);
        kiln.changeInput(Input.SAND, 4);
        assertEquals(199, kiln.cook);
        kiln.changeInput(Input.SAND, 3);
        assertEquals(0, kiln.cook);
        kiln.changeInput(Input.SAND, 4);
        tick(kiln, 199);
        kiln.changeInput(Input.CLAY, 4);
        kiln.tick(false);
        assertEquals(1, kiln.cook);
        assertEquals(0, kiln.outputCount);
    }

    @Test
    public void invalidHeatAndImpossibleWorkCannotResume() {
        KilnSmelting kiln = load(Input.SAND, 4, 1);
        tick(kiln, 199);
        kiln.validate(64, 64);
        for (int invalid : new int[] { 0, 3 }) {
            kiln.fuelHeat = invalid;
            assertThrows(IllegalArgumentException.class, () -> kiln.validate(64, 64));
        }
        kiln.fuelHeat = 2;
        kiln.inputCount = 3;
        assertThrows(IllegalArgumentException.class, () -> kiln.validate(64, 64));
        kiln.inputCount = 4;
        kiln.output = Product.GLASS;
        kiln.outputCount = 1;
        assertThrows(IllegalArgumentException.class, () -> kiln.validate(64, 64));
    }

    private static KilnSmelting load(Input input, int amount, int heat) {
        KilnSmelting kiln = new KilnSmelting();
        kiln.changeInput(input, amount);
        kiln.fuelCount = 1;
        kiln.fuelHeat = heat;
        return kiln;
    }

    private static void tick(KilnSmelting kiln, int ticks) {
        for (int i = 0; i < ticks; i++) kiln.tick(false);
    }
}
