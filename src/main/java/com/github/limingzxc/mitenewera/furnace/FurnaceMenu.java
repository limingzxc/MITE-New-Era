package com.github.limingzxc.mitenewera.furnace;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ICrafting;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

import com.github.limingzxc.mitenewera.inventory.FurnaceOutputPickup;

import cpw.mods.fml.common.FMLCommonHandler;

public final class FurnaceMenu extends Container {

    private final SurvivalFurnace tile;
    private final int[] last = { -1, -1, -1, -1 };
    private boolean dispatch;
    public int cook, burn, duration, heat;

    public FurnaceMenu(InventoryPlayer inventory, SurvivalFurnace tile) {
        this.tile = tile;
        for (int i = 0; i < 3; i++) {
            int index = i;
            addSlotToContainer(new Slot(tile, i, i == 2 ? 116 : 56, i == 2 ? 35 : i == 0 ? 17 : 53) {

                @Override
                public boolean isItemValid(ItemStack stack) {
                    return tile.isItemValidForSlot(index, stack);
                }
            });
        }
        for (int i = 0; i < 36; i++) {
            int row = i / 9;
            addSlotToContainer(new Slot(inventory, (i + 9) % 36, 8 + i % 9 * 18, row == 3 ? 142 : 84 + row * 18));
        }
    }

    @Override
    public boolean canInteractWith(EntityPlayer player) {
        return tile.isUseableByPlayer(player);
    }

    @Override
    public void detectAndSendChanges() {
        super.detectAndSendChanges();
        int[] now = { tile.cookTicks(), tile.burnTicks(), tile.fuelDuration(), tile.heatLevel() };
        for (int i = 0; i < now.length; i++) if (now[i] != last[i]) {
            for (Object c : crafters) ((ICrafting) c).sendProgressBarUpdate(this, i, now[i]);
            last[i] = now[i];
        }
    }

    @Override
    public void updateProgressBar(int key, int value) {
        if (key == 0) cook = value;
        if (key == 1) burn = value;
        if (key == 2) duration = value;
        if (key == 3) heat = value;
    }

    private void reward(EntityPlayer player, ItemStack before) {
        if (before == null || player.worldObj.isRemote) return;
        ItemStack current = tile.getStackInSlot(2);
        int taken = before.stackSize - (current == null ? 0 : current.stackSize);
        if (taken <= 0) return;
        before.stackSize = taken;
        int xp = SurvivalFurnace.reward(before) * taken;
        if (xp > 0) player.addExperience(xp);
        FMLCommonHandler.instance()
            .firePlayerSmeltedEvent(player, before);
    }

    @Override
    public ItemStack slotClick(int index, int button, int mode, EntityPlayer player) {
        if (dispatch || !canInteractWith(player)) return null;
        ItemStack before = tile.output();
        dispatch = true;
        try {
            ItemStack cursor = player.inventory.getItemStack();
            if (index == 2 && mode == 0
                && (button == 0 || button == 1)
                && before != null
                && cursor != null
                && cursor.isItemEqual(before)
                && ItemStack.areItemStackTagsEqual(cursor, before)) {
                return FurnaceOutputPickup.pickup(getSlot(2), button, player);
            }
            return super.slotClick(index, button, mode, player);
        } finally {
            try {
                reward(player, before);
            } finally {
                dispatch = false;
            }
        }
    }

    @Override
    public ItemStack transferStackInSlot(EntityPlayer player, int index) {
        if (index < 0 || index >= inventorySlots.size() || !canInteractWith(player)) return null;
        Slot source = getSlot(index);
        ItemStack stack = source.getStack();
        if (stack == null) return null;
        ItemStack before = stack.copy();
        if (index < 3) {
            if (!mergeItemStack(stack, 3, 39, true)) return null;
        } else {
            int to = tile.isItemValidForSlot(0, stack) ? 0 : tile.isItemValidForSlot(1, stack) ? 1 : -1;
            if (to < 0 || !mergeItemStack(stack, to, to + 1, false)) return null;
        }
        if (stack.stackSize == 0) source.putStack(null);
        else source.onSlotChanged();
        source.onPickupFromSlot(player, stack);
        if (index == 2 && !dispatch) reward(player, before.copy());
        return before;
    }
}
