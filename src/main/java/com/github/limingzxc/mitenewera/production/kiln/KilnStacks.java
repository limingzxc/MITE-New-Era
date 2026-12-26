package com.github.limingzxc.mitenewera.production.kiln;

import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import com.github.limingzxc.mitenewera.content.R196ContentItems;
import com.github.limingzxc.mitenewera.production.kiln.KilnSmelting.Input;
import com.github.limingzxc.mitenewera.production.kiln.KilnSmelting.Product;

/** The window and the top of the furnace use the same untagged, exact-metadata admission policy. */
final class KilnStacks {

    static final int FUEL_LIMIT = 16;

    private KilnStacks() {}

    static boolean accepts(int slot, ItemStack stack) {
        if (stack == null || stack.hasTagCompound()
            || stack.stackSize <= 0
            || stack.stackSize > stack.getMaxStackSize()) return false;
        if (slot == 0) return stack.getItemDamage() == 0 && input(stack.getItem()) != null;
        return slot == 1 && fuelDecision(stack) == FurnaceBody.FuelDecision.ACCEPT;
    }

    static FurnaceBody.FuelDecision fuelDecision(ItemStack stack) {
        FurnaceFuel fuel = fuel(stack);
        return fuel == null ? FurnaceBody.FuelDecision.NOT_FUEL : KilnSmelting.BODY.fuel(fuel.heat, false);
    }

    /** Only the current kiln's supported vanilla identities and exact metadata. */
    static FurnaceFuel fuel(ItemStack stack) {
        if (stack.getItem() == Items.coal && stack.getItemDamage() == 1) return FurnaceFuel.CHARCOAL;
        if (stack.getItemDamage() != 0) return null;
        if (stack.getItem() == Items.coal) return FurnaceFuel.COAL;
        if (stack.getItem() == Items.lava_bucket) return FurnaceFuel.LAVA_BUCKET;
        if (stack.getItem() == Items.blaze_rod) return FurnaceFuel.BLAZE_ROD;
        return null;
    }

    static Input input(Item item) {
        if (item == CopperKiln.block().ore) return Input.COPPER;
        if (item == Item.getItemFromBlock(Blocks.sand)) return Input.SAND;
        if (item == Item.getItemFromBlock(Blocks.sandstone)) return Input.SANDSTONE;
        if (item == Items.clay_ball) return Input.CLAY;
        return null;
    }

    static Item item(Input type) {
        switch (type) {
            case COPPER:
                return CopperKiln.block().ore;
            case SAND:
                return Item.getItemFromBlock(Blocks.sand);
            case SANDSTONE:
                return Item.getItemFromBlock(Blocks.sandstone);
            case CLAY:
                return Items.clay_ball;
            default:
                throw new AssertionError(type);
        }
    }

    static Product product(Item item) {
        if (item == R196ContentItems.copperIngot()) return Product.INGOT;
        if (item == Item.getItemFromBlock(Blocks.sandstone)) return Product.SANDSTONE;
        if (item == Item.getItemFromBlock(Blocks.glass)) return Product.GLASS;
        if (item == Items.brick) return Product.BRICK;
        throw new IllegalArgumentException("Invalid kiln product");
    }

    static Item item(Product type) {
        switch (type) {
            case INGOT:
                return R196ContentItems.copperIngot();
            case SANDSTONE:
                return Item.getItemFromBlock(Blocks.sandstone);
            case GLASS:
                return Item.getItemFromBlock(Blocks.glass);
            case BRICK:
                return Items.brick;
            default:
                throw new AssertionError(type);
        }
    }

    static ItemStack contents(KilnSmelting state, int slot) {
        switch (slot) {
            case 0:
                return state.inputCount == 0 ? null : new ItemStack(item(state.input), state.inputCount);
            case 1:
                return state.fuelCount == 0 ? null : new ItemStack(Items.coal, state.fuelCount, 2 - state.fuelHeat);
            case 2:
                return state.outputCount == 0 ? null : new ItemStack(item(state.output), state.outputCount);
            default:
                throw new IllegalArgumentException("Unknown kiln slot");
        }
    }
}
