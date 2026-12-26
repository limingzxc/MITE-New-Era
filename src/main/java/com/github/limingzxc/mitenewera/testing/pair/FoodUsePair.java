package com.github.limingzxc.mitenewera.testing.pair;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;

/** B04-04/06/08. Plant stock counts metabolism updates independently of the protein or fat award. */
final class FoodUsePair {

    static final int X = 7, Y = 63, Z = 9;

    private FoodUsePair() {}

    static void prepareSoil(World world) {
        if (!world.setBlock(X, Y, Z, Blocks.farmland, 7, 3) || !world.setBlock(X - 1, Y, Z, Blocks.water)
            || !world.setBlock(X, Y + 5, Z, Blocks.glowstone)) throw new AssertionError("Missing seed bed");
    }

    static boolean crop(World world) {
        return world.getBlock(X, Y, Z) == Blocks.farmland && world.getBlock(X, Y + 1, Z) == Blocks.wheat;
    }

    static boolean readyToPlant(EntityPlayer player, boolean a) {
        World world = player.worldObj;
        return world.getBlock(X, Y, Z) == Blocks.farmland && world.isAirBlock(X, Y + 1, Z)
            && !player.isUsingItem()
            && matches(player, a, false, 3);
    }

    static void seed(EntityPlayerMP player, boolean a) {
        PlayerState state = PlayerStateModule.get(player);
        state.setLongTermNutrition(60000, 60000, 60000);
        state.setFoodState(a ? 1 : 4, a ? 2 : 5, 0, 0, 0, 0);
        int count = PairSession.stewUse() ? 1 : PairSession.seedUse() || !a ? 3 : 2;
        player.inventory.setInventorySlotContents(0, new ItemStack(heldItem(false), count));
        player.inventoryContainer.detectAndSendChanges();
    }

    private static Item heldItem(boolean eaten) {
        if (PairSession.stewUse()) return eaten ? Items.bowl : Items.mushroom_stew;
        return PairSession.seedUse() ? Items.wheat_seeds : Items.cooked_beef;
    }

    static boolean matches(EntityPlayer player, boolean a, boolean eaten) {
        return matches(player, a, eaten, PairSession.stewUse() || eaten ? 1 : a ? 2 : 3);
    }

    private static boolean matches(EntityPlayer player, boolean a, boolean eaten, int amount) {
        boolean seeds = PairSession.seedUse();
        boolean stew = PairSession.stewUse();
        PlayerState state = PlayerStateModule.get(player);
        ItemStack stack = player.getHeldItem();
        if (state == null || state.getOwner() != player
            || stack == null
            || stack.getItem() != heldItem(eaten)
            || player.inventory.getItemStack() != null
            || player.inventory.currentItem != 0
            || stack.stackSize != amount) return false;
        for (int slot = 1; slot < player.inventory.mainInventory.length; slot++) {
            if (player.inventory.mainInventory[slot] != null) return false;
        }
        int baseline = state.getPhytonutrients();
        return baseline > 55000 && baseline <= 60000
            && state.getEssentialFat() - baseline == (seeds && eaten ? 2000 : 0)
            && state.getProtein() - baseline == (!seeds && !stew && eaten ? 80000 : 0)
            && state.getInsulinResistance() == 0
            && state.getSatiation() == (a ? eaten ? (seeds ? 2 : stew ? 3 : 6) : 1 : 4)
            && state.getNutrition() == (a ? eaten && !seeds ? 6 : 2 : 5);
    }

    static String describe(EntityPlayer player) {
        return (PairSession.seedUse() ? "crop=" + crop(player.worldObj) + " " : "") + "held="
            + player.getHeldItem()
            + " using="
            + player.isUsingItem()
            + " "
            + PairState.describe(player);
    }

    static void require(EntityPlayer player, boolean a, boolean eaten) {
        if (!matches(player, a, eaten) || (!a || eaten) && player.isUsingItem())
            throw new AssertionError(describe(player));
    }
}
