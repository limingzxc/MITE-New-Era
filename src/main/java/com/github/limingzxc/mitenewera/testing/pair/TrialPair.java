package com.github.limingzxc.mitenewera.testing.pair;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import com.github.limingzxc.mitenewera.crafting.trial.TrialContainer;
import com.github.limingzxc.mitenewera.crafting.trial.TrialCrafting;
import com.github.limingzxc.mitenewera.crafting.trial.TrialInventory;

/** D06-01/02. Level-zero hand and flint workbench orders. */
final class TrialPair {

    static final int X = 8, Y = 64, Z = 8;
    static final int PERIOD = 50;
    static final int SYNC_SLOT = 8;
    // The trial uses D0=50 for planks. CRAFT-002 gives 41 ticks at the flint station.
    static final int WOOD_PERIOD = 41;
    static final int[] LEFT = { 1, 2, 4, 5 };
    static final int[] RIGHT = { 5, 6, 8, 9 };

    private TrialPair() {}

    static TrialContainer table(EntityPlayer player) {
        if (!(player.openContainer instanceof TrialContainer)) return null;
        TrialContainer table = (TrialContainer) player.openContainer;
        return table.canInteractWith(player) && table.isPlayerNotUsingContainer(player)
            && ("trial_station".equals(table.benchId()) || "flint_bench".equals(table.benchId())) ? table : null;
    }

    static boolean station(World world) {
        return world.getBlock(X, Y, Z) == TrialCrafting.station();
    }

    static ItemStack fragment() {
        return new ItemStack(TrialInventory.item("flint_fragment"));
    }

    static boolean fragments(ItemStack value) {
        return value != null && value.stackSize > 0
            && value.stackSize <= value.getMaxStackSize()
            && ItemStack
                .areItemStacksEqual(value, new ItemStack(TrialInventory.item("flint_fragment"), value.stackSize));
    }

    private static boolean flint(ItemStack value) {
        return ItemStack.areItemStacksEqual(value, new ItemStack(TrialInventory.item("flint")));
    }

    static boolean supplied(EntityPlayer player) {
        if (!inventory(player, 4, false)) return false;
        for (int i = 9; i <= 12; i++) {
            if (!ItemStack.areItemStacksEqual(fragment(), player.inventory.getStackInSlot(i))) return false;
        }
        return true;
    }

    // Check every slot, including armor and the held cursor. Reject partial or unrelated stacks.
    static boolean inventory(EntityPlayer player, int chips, boolean product) {
        return inventory(player, chips, product, null);
    }

    private static boolean inventory(EntityPlayer player, int chips, boolean product, ItemStack extra) {
        return inventory(player, chips, product, extra, false);
    }

    private static boolean inventory(EntityPlayer player, int chips, boolean product, ItemStack extra, boolean sticks) {
        return inventory(player, chips, product, extra, sticks, null);
    }

    private static boolean inventory(EntityPlayer player, int chips, boolean product, ItemStack extra, boolean sticks,
        ItemStack second) {
        if (player.inventory.getItemStack() != null) return false;
        for (int i = 0; i < player.inventory.getSizeInventory(); i++) {
            ItemStack stack = player.inventory.getStackInSlot(i);
            if (stack == null) continue;
            if (i >= player.inventory.mainInventory.length) return false;
            if (fragments(stack)) chips -= stack.stackSize;
            else if (product && flint(stack)) product = false;
            else if (sticks && ItemStack.areItemStacksEqual(stack, new ItemStack(Items.stick, 4))) sticks = false;
            else if (ItemStack.areItemStacksEqual(stack, extra)) extra = null;
            else if (ItemStack.areItemStacksEqual(stack, second)) second = null;
            else return false;
        }
        return chips == 0 && !product && extra == null && second == null && !sticks;
    }

    static boolean empty(EntityPlayer player) {
        return cleared(table(player));
    }

    static boolean cleared(TrialContainer table) {
        if (table == null || table.running() || table.elapsed() != 0 || table.period() != 0) return false;
        for (int i = 0; i <= 9; i++) if (table.getSlot(i)
            .getHasStack()) return false;
        return true;
    }

    static boolean order(EntityPlayer player, boolean a, boolean running) {
        return matches(player, a, running) && (!running || table(player).elapsed() > 0);
    }

    static boolean matches(EntityPlayer player, boolean a, boolean running) {
        TrialContainer table = table(player);
        if (table == null || !"trial_station".equals(table.benchId())
            || !inventory(player, 0, false)
            || table.running() != running
            || table.paused()
            || table.period() != PERIOD
            || table.elapsed() >= PERIOD
            || (!running && table.elapsed() != 0)
            || !flint(
                table.getSlot(0)
                    .getStack()))
            return false;
        int[] slots = a ? LEFT : RIGHT;
        int index = 0;
        for (int slot = 1; slot <= 9; slot++) {
            ItemStack value = table.getSlot(slot)
                .getStack();
            if (index < slots.length && slot == slots[index]) {
                if (!ItemStack.areItemStacksEqual(fragment(), value)) return false;
                index++;
            } else if (value != null) return false;
        }
        return index == 4;
    }

    static Block flintBench() {
        return Block.getBlockFromItem(TrialInventory.item("flint_bench"));
    }

    static ItemStack log(boolean a) {
        return new ItemStack(Blocks.log, 1, a ? 1 : 2);
    }

    private static ItemStack planks(boolean a) {
        return new ItemStack(Blocks.planks, 4, a ? 1 : 2);
    }

    static boolean vanillaReady(EntityPlayer player, boolean a, boolean sticks) {
        if (player.openContainer != player.inventoryContainer) return false;
        for (int i = 0; i <= 4; i++) if (player.inventoryContainer.getSlot(i)
            .getHasStack()) return false;
        return sticks ? sticksDone(player, a, true)
            : inventory(player, a ? 4 : 0, !a, log(a))
                && ItemStack.areItemStacksEqual(player.inventory.getStackInSlot(35), log(a));
    }

    static boolean blocked(EntityPlayer player, boolean a, boolean sticks) {
        if (player.openContainer != player.inventoryContainer || !inventory(player, a ? 4 : 0, !a, null, sticks))
            return false;
        ItemStack material = sticks ? planks(a) : log(a);
        material.stackSize = 1;
        for (int i = 0; i <= 4; i++) {
            ItemStack actual = player.inventoryContainer.getSlot(i)
                .getStack();
            if (!ItemStack.areItemStacksEqual(actual, i == 1 || sticks && i == 3 ? material : null)) return false;
        }
        return true;
    }

    static int remainingSlot(EntityPlayer player, boolean a) {
        ItemStack remainder = planks(a);
        remainder.stackSize = 2;
        for (int i = 9; i < 45; i++) {
            if (ItemStack.areItemStacksEqual(
                player.inventoryContainer.getSlot(i)
                    .getStack(),
                remainder)) return i;
        }
        throw new AssertionError("Missing two planks");
    }

    static boolean suppliedWood(EntityPlayer player, boolean a) {
        return empty(player) && "flint_bench".equals(table(player).benchId())
            && ItemStack.areItemStacksEqual(player.inventory.getStackInSlot(35), log(a))
            && inventory(player, a ? 4 : 0, !a, log(a));
    }

    static boolean woodOrder(EntityPlayer player, boolean a, boolean running) {
        return woodMatches(player, a, running) && (!running || table(player).elapsed() > 0);
    }

    static boolean woodMatches(EntityPlayer player, boolean a, boolean running) {
        TrialContainer table = table(player);
        if (table == null || !"flint_bench".equals(table.benchId())
            || !inventory(player, a ? 4 : 0, !a)
            || table.running() != running
            || table.paused()
            || table.period() != WOOD_PERIOD
            || (running ? table.elapsed() < 0 || table.elapsed() >= WOOD_PERIOD : table.elapsed() != 0)) return false;
        if (!ItemStack.areItemStacksEqual(
            table.getSlot(0)
                .getStack(),
            planks(a))) return false;
        for (int i = 1; i <= 9; i++) {
            if (!ItemStack.areItemStacksEqual(
                table.getSlot(i)
                    .getStack(),
                i == 5 ? log(a) : null)) return false;
        }
        return true;
    }

    static boolean recoveredSpruce(EntityPlayer player, boolean open) {
        return (open ? empty(player) : player.openContainer == player.inventoryContainer)
            && inventory(player, 4, false, log(true));
    }

    static boolean carryingSpruce(EntityPlayer player) {
        return empty(player) && inventory(player, 0, true, planks(false), false, log(true));
    }

    static int spruceSlot(EntityPlayer player) {
        TrialContainer window = table(player);
        for (int i = 10; i < 46; i++) {
            if (ItemStack.areItemStacksEqual(
                window.getSlot(i)
                    .getStack(),
                log(true))) return i;
        }
        throw new AssertionError("Missing spruce log in window");
    }

    static int plankSlot(EntityPlayer player, boolean a) {
        TrialContainer table = table(player);
        for (int i = 10; i < 46; i++) {
            if (ItemStack.areItemStacksEqual(
                table.getSlot(i)
                    .getStack(),
                planks(a))) return i;
        }
        throw new AssertionError("Missing four planks in window");
    }

    static boolean stickOrder(EntityPlayer player, boolean a, boolean running) {
        TrialContainer table = table(player);
        if (table == null || !"flint_bench".equals(table.benchId())
            || table.running() != running
            || table.paused()
            || table.period() != WOOD_PERIOD
            || table.elapsed() >= WOOD_PERIOD
            || (table.elapsed() > 0) != running
            || !ItemStack.areItemStacksEqual(
                table.getSlot(0)
                    .getStack(),
                new ItemStack(Items.stick, 4)))
            return false;
        ItemStack wood = planks(a);
        wood.stackSize = 1;
        for (int i = 1; i <= 9; i++) {
            if (!ItemStack.areItemStacksEqual(
                table.getSlot(i)
                    .getStack(),
                i == 5 || i == 8 ? wood : null)) return false;
        }
        wood.stackSize = 2;
        return inventory(player, a ? 4 : 0, !a, wood);
    }

    static boolean sticksDone(EntityPlayer player, boolean a, boolean closed) {
        ItemStack remainder = planks(a);
        remainder.stackSize = 2;
        return station(player.worldObj) && player.worldObj.getBlock(X + 1, Y, Z) == flintBench()
            && (closed ? player.openContainer == player.inventoryContainer : empty(player))
            && inventory(player, a ? 4 : 0, !a, remainder, true);
    }

    static boolean woodDone(EntityPlayer player, boolean a) {
        return station(player.worldObj) && player.worldObj.getBlock(X + 1, Y, Z) == flintBench()
            && empty(player)
            && inventory(player, a ? 4 : 0, !a, planks(a));
    }

    static boolean settled(EntityPlayer player, boolean a) {
        return station(player.worldObj) && player.openContainer == player.inventoryContainer
            && inventory(player, a ? 4 : 0, !a);
    }
}
