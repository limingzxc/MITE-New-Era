package com.github.limingzxc.mitenewera.inventory;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ContainerFurnace;
import net.minecraft.inventory.Slot;
import net.minecraft.inventory.SlotFurnace;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import com.github.limingzxc.mitenewera.item.ITransportAuxItem;
import com.github.limingzxc.mitenewera.item.repair.IRejectVanillaRepair;
import com.github.limingzxc.mitenewera.production.kiln.KilnContainer;

/** DIFF-P-086 partial pickup for ordinary, stackable furnace and kiln output. */
public final class FurnaceOutputPickup {

    private FurnaceOutputPickup() {}

    /** Other containers and output implementations retain their own transaction semantics. */
    public static boolean canHandle(Container container, int slotId, int button, int mode, EntityPlayer player) {
        if (container == null || container.getClass() != ContainerFurnace.class && !(container instanceof KilnContainer)
            || slotId != 2
            || mode != 0
            || (button != 0 && button != 1)
            || player == null) return false;
        Slot slot = container.getSlot(slotId);
        ItemStack cursor = player.inventory.getItemStack();
        return (container instanceof KilnContainer || slot.getClass() == SlotFurnace.class) && slot.canTakeStack(player)
            && cursor != null
            && !slot.isItemValid(cursor)
            && canCombine(slot.getStack(), cursor);
    }

    /** Called only after canHandle and the enclosing Container's drag-state check succeed. */
    public static ItemStack pickup(Slot slot, int button, EntityPlayer player) {
        ItemStack output = slot.getStack();
        ItemStack cursor = player.inventory.getItemStack();
        ItemStack original = output.copy();
        int count = plannedPickupCount(output.stackSize, cursor.stackSize, cursor.getMaxStackSize(), button);
        if (count > 0) {
            // SlotFurnace records this exact amount for XP and its normal smelting callback.
            slot.decrStackSize(count);
            cursor.stackSize += count;
            slot.onPickupFromSlot(player, cursor);
        }
        slot.onSlotChanged();
        // slotClick's transaction return value describes the original slot, not the moved portion.
        return original;
    }

    static boolean canCombine(ItemStack output, ItemStack cursor) {
        if (output == null || cursor == null || output.getItem() != cursor.getItem()) return false;
        Item item = output.getItem();
        if (item == null) return false;
        int limit = cursor.getMaxStackSize();
        if (item instanceof ITransportAuxItem || item instanceof IRejectVanillaRepair
            || item.getMaxDamage(output) > 0
            || item.getMaxDamage(cursor) > 0
            || limit <= 1
            || limit > 64
            || output.getMaxStackSize() != limit
            || output.stackSize <= 0
            || output.stackSize > limit
            || cursor.stackSize <= 0
            || cursor.stackSize > limit) return false;
        // Preserve the original output-pickup branch's subtype policy, including plain-item aux.
        return (!output.getHasSubtypes() || output.getItemDamage() == cursor.getItemDamage())
            && ItemStack.areItemStackTagsEqual(output, cursor);
    }

    static int plannedPickupCount(int outputCount, int cursorCount, int limit, int button) {
        if ((button != 0 && button != 1) || limit <= 1
            || limit > 64
            || outputCount <= 0
            || outputCount > limit
            || cursorCount <= 0
            || cursorCount >= limit) return 0;
        int requested = button == 0 ? outputCount : (outputCount + 1) / 2;
        return Math.min(requested, limit - cursorCount);
    }
}
