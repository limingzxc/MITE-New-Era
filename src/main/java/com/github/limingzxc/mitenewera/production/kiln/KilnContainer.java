package com.github.limingzxc.mitenewera.production.kiln;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ICrafting;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** A view of the placed kiln. Closing it leaves its slots and burn timer in the world. */
public final class KilnContainer extends Container {

    public static final int GUI_ID = 2;
    private final EntityPlayer owner;
    private final CopperKilnTile kiln;
    private int burn = -1;
    private int cook = -1;

    public static KilnContainer open(EntityPlayer player, World world, int x, int y, int z) {
        if (player.worldObj != world || !world.blockExists(x, y, z) || world.getBlock(x, y, z) != CopperKiln.block())
            return null;
        TileEntity tile = world.getTileEntity(x, y, z);
        if (!(tile instanceof CopperKilnTile) || tile.isInvalid()) return null;
        return new KilnContainer(player, (CopperKilnTile) tile);
    }

    private KilnContainer(EntityPlayer player, CopperKilnTile kiln) {
        this.owner = player;
        this.kiln = kiln;
        addSlotToContainer(slot(0, 56, 17));
        addSlotToContainer(slot(1, 56, 53));
        addSlotToContainer(slot(2, 116, 35));
        for (int i = 0; i < 27; i++) {
            addSlotToContainer(new Slot(player.inventory, 9 + i, 8 + 18 * (i % 9), 84 + 18 * (i / 9)));
        }
        for (int i = 0; i < 9; i++) {
            addSlotToContainer(new Slot(player.inventory, i, 8 + 18 * i, 142));
        }
    }

    private Slot slot(int index, int x, int y) {
        return new Slot(kiln.slots(), index, x, y) {

            @Override
            public int getSlotStackLimit() {
                if (index != 1) return super.getSlotStackLimit();
                // Preserve legacy counts above the new cap. Never give a merge a negative space.
                return getHasStack() ? Math.max(KilnStacks.FUEL_LIMIT, getStack().stackSize) : KilnStacks.FUEL_LIMIT;
            }

            @Override
            public boolean isItemValid(ItemStack stack) {
                if (index == 1 && getHasStack() && getStack().stackSize > KilnStacks.FUEL_LIMIT) return false;
                return KilnStacks.accepts(index, stack);
            }
        };
    }

    @Override
    public boolean canInteractWith(EntityPlayer player) {
        return player == owner && player.isEntityAlive()
            && !player.isPlayerSleeping()
            && player.worldObj == kiln.getWorldObj()
            && !kiln.isInvalid()
            && player.getDistanceSq(kiln.xCoord + .5, kiln.yCoord + .5, kiln.zCoord + .5) <= 64
            && player.worldObj.getTileEntity(kiln.xCoord, kiln.yCoord, kiln.zCoord) == kiln;
    }

    private boolean active(EntityPlayer player) {
        return player.openContainer == this && canInteractWith(player);
    }

    @Override
    public ItemStack slotClick(int slot, int button, int mode, EntityPlayer player) {
        if (!active(player) || (slot < 0 && slot != -999) || slot >= inventorySlots.size()) return null;
        if (slot == -999 && mode != 0 && mode != 5) return null;
        // Native hotbar swaps into empty slots do not consult getSlotStackLimit.
        if (slot == 1 && mode == 2 && button >= 0 && button < 9 && !getSlot(1).getHasStack()) {
            ItemStack hotbar = player.inventory.getStackInSlot(button);
            if (hotbar != null && hotbar.stackSize > KilnStacks.FUEL_LIMIT) return null;
        }
        // Shift can recursively retry. Each successful merge settles in transferStackInSlot.
        if (mode == 1) return super.slotClick(slot, button, mode, player);
        int before = kiln.outputCount();
        ItemStack result = super.slotClick(slot, button, mode, player);
        // Includes double-click collection initiated from an empty player slot.
        kiln.awardPickup(player, before);
        return result;
    }

    @Override
    public ItemStack transferStackInSlot(EntityPlayer player, int index) {
        if (!active(player) || index < 0 || index >= inventorySlots.size()) return null;
        Slot from = getSlot(index);
        ItemStack stack = from.getStack();
        if (stack == null) return null;
        ItemStack original = stack.copy();
        // Vanilla mergeItemStack does not perform admission checks on its destination.
        if (index < 3) {
            if (!mergeItemStack(stack, 3, 39, true)) return null;
        } else {
            int target = getSlot(0).isItemValid(stack) ? 0 : getSlot(1).isItemValid(stack) ? 1 : -1;
            if (target < 0) return null;
            Slot destination = getSlot(target);
            ItemStack current = destination.getStack();
            if (current != null && !current.isItemEqual(stack)) return null;
            int present = current == null ? 0 : current.stackSize;
            int space = Math.min(destination.getSlotStackLimit(), stack.getMaxStackSize()) - present;
            if (space <= 0) return null;
            ItemStack merged = stack.splitStack(Math.min(space, stack.stackSize));
            merged.stackSize += present;
            destination.putStack(merged);
        }
        if (stack.stackSize == 0) from.putStack(null);
        else from.onSlotChanged();
        from.onPickupFromSlot(player, stack);
        if (index == 2) kiln.awardPickup(player, original.stackSize);
        return original;
    }

    @Override
    public void detectAndSendChanges() {
        super.detectAndSendChanges();
        if (owner.worldObj.isRemote || crafters.isEmpty()) return;
        for (ICrafting viewer : crafters) {
            if (burn != kiln.burn()) viewer.sendProgressBarUpdate(this, 0, kiln.burn());
            if (cook != kiln.cook()) viewer.sendProgressBarUpdate(this, 1, kiln.cook());
        }
        burn = kiln.burn();
        cook = kiln.cook();
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void updateProgressBar(int key, int value) {
        if (key == 0) burn = value;
        if (key == 1) cook = value;
    }

    public int flameHeight() {
        return burn > 0 ? 1 + 12 * burn / KilnSmelting.COAL_TICKS : 0;
    }

    public int arrowWidth() {
        return cook > 0 ? 1 + 23 * cook / KilnSmelting.COOK_TICKS : 0;
    }
}
