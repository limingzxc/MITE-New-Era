package com.github.limingzxc.mitenewera.testing.pair;

import net.minecraft.block.Block;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import com.github.limingzxc.mitenewera.crafting.trial.TrialContainer;
import com.github.limingzxc.mitenewera.crafting.trial.TrialInventory;

/** E04-03, P19. Two clients share a placed copper bench. Only B supplies tools. */
final class PairRepair {

    private static final int X = 9, Y = 64, Z = 8;
    // Trial D0 1200 / 2, base 244, level 5 and copper bench bonuses.
    private static final int PERIOD = 174;

    private PairRepair() {}

    static void place(World world) {
        if (!world.isAirBlock(X, Y, Z)
            || !world.setBlock(X, Y, Z, Block.getBlockFromItem(TrialInventory.item("copper_bench")))) {
            throw new AssertionError("Could not place copper workbench");
        }
    }

    static boolean placed(World world) {
        return world.getBlock(X, Y, Z) == Block.getBlockFromItem(TrialInventory.item("copper_bench"));
    }

    static void open(EntityPlayerMP a, EntityPlayerMP b) {
        if (a.worldObj != b.worldObj || !placed(b.worldObj)
            || b.inventory.getStackInSlot(9) != null
            || b.inventory.getStackInSlot(10) != null) throw new AssertionError("Unexpected workbench setup");
        b.inventory.setInventorySlotContents(9, tool(3800));
        b.inventory.setInventorySlotContents(10, tool(3000));
        for (EntityPlayerMP player : new EntityPlayerMP[] { a, b }) {
            if (!player.theItemInWorldManager
                .activateBlockOrUseItem(player, player.worldObj, null, X, Y, Z, 3, .5F, .5F, 1F) || !empty(player))
                throw new AssertionError("Missing private workbench");
        }
    }

    private static ItemStack tool(int damage) {
        ItemStack stack = new ItemStack(TrialInventory.item("copper_pickaxe"));
        stack.setItemDamage(damage);
        return stack;
    }

    private static boolean matches(ItemStack stack, int damage) {
        return stack != null && stack.getMaxDamage() == 4800
            && stack.getItemDamage() == damage
            && ItemStack.areItemStacksEqual(stack, tool(damage));
    }

    static boolean supplied(EntityPlayer b) {
        return matches(b.inventory.getStackInSlot(9), 3800) && matches(b.inventory.getStackInSlot(10), 3000);
    }

    private static TrialContainer bench(EntityPlayer player) {
        if (!(player.openContainer instanceof TrialContainer)) return null;
        TrialContainer table = (TrialContainer) player.openContainer;
        return table.canInteractWith(player) && table.isPlayerNotUsingContainer(player)
            && "copper_bench".equals(table.benchId())
            && player.inventory.getItemStack() == null ? table : null;
    }

    static boolean empty(EntityPlayer player) {
        TrialContainer table = bench(player);
        if (table == null || table.running() || table.elapsed() != 0 || table.period() != 0) return false;
        for (int i = 0; i <= 9; i++) {
            if (table.getSlot(i)
                .getHasStack()) return false;
        }
        return true;
    }

    static boolean preview(EntityPlayer player, boolean running, boolean won) {
        TrialContainer table = bench(player);
        if (table == null || table.running() != running
            || table.paused()
            || table.period() != PERIOD
            || table.elapsed() >= PERIOD
            || (running ? table.elapsed() <= 0 : table.elapsed() != 0)
            || !PairKiln.inventory(player, won, true)) return false;
        for (int i = 0; i <= 9; i++) {
            ItemStack stack = table.getSlot(i)
                .getStack();
            int expected = i == 0 ? 2000 : i == 1 ? 3800 : i == 9 ? 3000 : 0;
            if (expected == 0 ? stack != null : !matches(stack, expected)) return false;
        }
        return true;
    }

    // B keeps the four bricks and one repaired tool. Either player may hold the four-ingot batch.
    private static int ingots(EntityPlayer player, boolean repaired) {
        if (player.inventory.getItemStack() != null) return -1;
        boolean found = false;
        boolean bricks = false;
        int count = 0;
        for (int i = 0; i < player.inventory.getSizeInventory(); i++) {
            ItemStack stack = player.inventory.getStackInSlot(i);
            if (stack == null) continue;
            if (i >= player.inventory.mainInventory.length) return -1;
            if (!found && matches(stack, 2000)) found = true;
            else if (!bricks && ItemStack.areItemStacksEqual(stack, PairKiln.bricks())) bricks = true;
            else if (count == 0 && ItemStack.areItemStacksEqual(stack, PairKiln.batch())) count = 4;
            else return -1;
        }
        return found == repaired && bricks == repaired ? count : -1;
    }

    static boolean saved(EntityPlayer player, boolean a, boolean won, boolean afterDeath) {
        int count = ingots(player, !a);
        // Only A dies. If A won, that stack can drop and either player can pick it up in the chamber.
        return afterDeath && a == won ? count >= 0 : count == (won ? 4 : 0);
    }

    static void requireResult(EntityPlayerMP a, EntityPlayerMP b, String winner, boolean afterDeath) {
        int first = ingots(a, false);
        int second = ingots(b, true);
        if (first < 0 || second < 0
            || !("A".equals(winner) || "B".equals(winner))
            || (!afterDeath && "A".equals(winner) && first != 4)
            || ("B".equals(winner) && second != 4)) throw new AssertionError("Unexpected post-repair inventory");
        int total = first + second;
        for (Object entity : b.worldObj.loadedEntityList) {
            if (!(entity instanceof EntityItem)) continue;
            EntityItem drop = (EntityItem) entity;
            if (drop.isDead) continue;
            ItemStack stack = drop.getEntityItem();
            if (stack.getItem() == Items.brick) throw new AssertionError("Dropped extra bricks");
            if (stack.getItem() == TrialInventory.item("copper_pickaxe"))
                throw new AssertionError("Dropped extra tool");
            if (stack.getItem() == TrialInventory.item("copper_ingot")) {
                if (!ItemStack.areItemStacksEqual(stack, PairKiln.batch())) throw new AssertionError("Changed batch");
                total += stack.stackSize;
            }
        }
        if (total != 4) throw new AssertionError("Expected four ingots in inventories and drops, got " + total);
    }
}
