package com.github.limingzxc.mitenewera.testing.pair;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/** B06-06. Observe actual server interactions and production snapshots, never repair a predicted slot here. */
public final class PlacementPair {

    static final int Y = 64, Z = 9;
    private static final int STOCK = 100000;
    private final EntityPlayerMP first;
    private final EntityPlayerMP second;
    private int requestsA;
    private int requestsB;

    PlacementPair(EntityPlayerMP first, EntityPlayerMP second) {
        this.first = first;
        this.second = second;
    }

    static int x(boolean a) {
        return a ? 7 : 9;
    }

    static void seed(EntityPlayerMP player, boolean a) {
        PlayerState state = PlayerStateModule.get(player);
        state.setLongTermNutrition(STOCK, STOCK, STOCK);
        state.setFoodState(a ? 5 : 0, a ? 4 : 0, a ? .5f : 1.5f, 0, 0, 0);
        player.inventory.setInventorySlotContents(0, new ItemStack(Blocks.stone, 2));
        player.inventoryContainer.detectAndSendChanges();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void rightClick(PlayerInteractEvent event) {
        EntityPlayer player = event.entityPlayer;
        boolean a = player == first;
        if ((!a && player != second) || event.action != PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK
            || event.x != x(a)
            || event.y != Y - 1
            || event.z != Z
            || event.face != 1
            || !ready(player, a)) return;
        if (a) requestsA++;
        else requestsB++;
    }

    boolean received() {
        return requestsA == 1 && requestsB == 1;
    }

    private static boolean inventory(EntityPlayer player, int count) {
        if (player.inventory.currentItem != 0 || player.inventory.getItemStack() != null
            || !ItemStack.areItemStacksEqual(player.getHeldItem(), new ItemStack(Blocks.stone, count))) return false;
        for (int i = 1; i < player.inventory.mainInventory.length; i++) {
            if (player.inventory.mainInventory[i] != null) return false;
        }
        return true;
    }

    private static float charge(EntityPlayer player, boolean a) {
        PlayerState state = PlayerStateModule.get(player);
        if (state == null || state.getOwner() != player
            || player.dimension != 0
            || !player.isEntityAlive()
            || player.capabilities.isCreativeMode
            || player.capabilities.disableDamage
            || !(a ? "MNEA" : "MNEB").equals(player.getCommandSenderName())
            || state.getSatiation() != (a ? 5 : 0)
            || state.getNutrition() != (a ? 4 : 0)
            || state.getProtein() <= 0
            || state.getProtein() > STOCK
            || state.getEssentialFat() != state.getProtein()
            || state.getPhytonutrients() != state.getProtein()) {
            return Float.NaN;
        }
        return state.getHunger() - (a ? .5f : 1.5f) - (STOCK - state.getProtein()) * .002f;
    }

    static boolean ready(EntityPlayer player, boolean a) {
        World world = player.worldObj;
        return world.getBlock(x(a), Y - 1, Z) == Blocks.stone && world.isAirBlock(x(a), Y, Z)
            && inventory(player, 2)
            && Math.abs(charge(player, a)) < .001f;
    }

    static boolean predicted(EntityPlayer player, boolean a) {
        return player.worldObj.getBlock(x(a), Y, Z) == Blocks.stone && inventory(player, 1)
            && Math.abs(charge(player, a)) < .001f;
    }

    static boolean settled(EntityPlayer player, boolean a) {
        World world = player.worldObj;
        return world.getBlock(x(true), Y - 1, Z) == Blocks.stone && world.getBlock(x(false), Y - 1, Z) == Blocks.stone
            && world.getBlock(x(true), Y, Z) == Blocks.stone
            && world.isAirBlock(x(false), Y, Z)
            && inventory(player, a ? 1 : 2)
            && Math.abs(charge(player, a) - (a ? 1.5f : 0)) < .001f;
    }

    static String describe(EntityPlayer player, boolean a) {
        return "held=" + player.getHeldItem()
            + " stoneA="
            + (player.worldObj.getBlock(x(true), Y, Z) == Blocks.stone)
            + " airB="
            + player.worldObj.isAirBlock(x(false), Y, Z)
            + " charge="
            + charge(player, a)
            + " "
            + PairState.describe(player);
    }
}
