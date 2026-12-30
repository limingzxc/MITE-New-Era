package com.github.limingzxc.mitenewera.furnace;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityHopper;

import com.github.limingzxc.mitenewera.furnace.FurnaceCatalog.Material;
import com.github.limingzxc.mitenewera.player.PlayerState;

/**
 * P17. One serial owner issues one request per action. The isolated adapter accepts concrete,
 * detached inventories only. No vanilla smelting callback or production-time XP is involved.
 */
public final class FurnaceExtraction {

    private final Map<Material, Integer> rewards = new EnumMap<>(Material.class);

    public FurnaceExtraction(Map<Material, Integer> perItem) {
        for (Map.Entry<Material, Integer> entry : perItem.entrySet()) {
            Integer xp = entry.getValue();
            if (xp == null || xp < 0) throw new IllegalArgumentException("Invalid experience reward");
            rewards.put(entry.getKey(), xp);
        }
    }

    public Request player(HeatFurnace source, InventoryPlayer inventory, int slot, int requested, PlayerState state,
        boolean creative, float health) {
        Objects.requireNonNull(state);
        return new Request(source, inventory, slot, requested, state, creative, health);
    }

    public Request hopper(HeatFurnace source, TileEntityHopper hopper) {
        return new Request(source, hopper, -1, 1, null, false, 0);
    }

    public final class Request {

        private final HeatFurnace source;
        private final Object expected;
        private final IInventory destination;
        private final int slot;
        private final int requested;
        private final PlayerState player;
        private final boolean creative;
        private final float health;
        private boolean attempted;

        private Request(HeatFurnace source, IInventory destination, int slot, int requested, PlayerState player,
            boolean creative, float health) {
            this.source = source;
            expected = source.outputIdentity();
            this.destination = Objects.requireNonNull(destination);
            this.slot = slot;
            this.requested = requested;
            this.player = player;
            this.creative = creative;
            this.health = health;
        }

        public Result commit() {
            if (attempted) return Result.REJECTED;
            attempted = true;
            if (expected == null || source.outputIdentity() != expected
                || requested <= 0
                || source.hasWorldObj()
                || source.isInvalid()) return Result.REJECTED;
            Integer rate = rewards.get(source.product());
            if (rate == null) return Result.REJECTED;
            ItemStack product = source.output();
            if (player != null) {
                InventoryPlayer inventory = (InventoryPlayer) destination;
                if (inventory.getClass() != InventoryPlayer.class || inventory.player != null
                    || player.getOwner() != null
                    || slot < 0
                    || slot >= inventory.mainInventory.length) return Result.REJECTED;
                return transfer(product, slot, rate);
            }
            TileEntityHopper hopper = (TileEntityHopper) destination;
            if (hopper.getClass() != TileEntityHopper.class || hopper.hasWorldObj()
                || hopper.isInvalid()
                || hopper.xCoord != source.xCoord
                || hopper.zCoord != source.zCoord
                || (long) hopper.yCoord + 1 != source.yCoord) return Result.REJECTED;
            for (int i = 0; i < hopper.getSizeInventory(); i++) {
                Result result = transfer(product, i, rate);
                if (result.moved > 0) return result;
            }
            return Result.REJECTED;
        }

        private Result transfer(ItemStack product, int index, int rate) {
            if (!destination.isItemValidForSlot(index, product)) return Result.REJECTED;
            ItemStack current = destination.getStackInSlot(index);
            if (current != null && (current.stackSize <= 0 || !product.isItemEqual(current)
                || !ItemStack.areItemStackTagsEqual(current, product))) return Result.REJECTED;
            int existing = current == null ? 0 : current.stackSize;
            int limit = Math.min(source.productLimit(), destination.getInventoryStackLimit());
            int moved = Math.min(Math.min(requested, product.stackSize), limit - existing);
            if (moved <= 0) return Result.REJECTED;
            long reward = (long) moved * rate;
            if (reward > Integer.MAX_VALUE) return Result.REJECTED;
            int xp = (int) reward;

            // Exact detached inventory classes have plain array setters. Finish all fallible
            // validation, including B01's checked change, before replacing either stack.
            if (player != null && xp > 0) {
                if (!Float.isFinite(health) || (long) player.getRawXp() + xp > Integer.MAX_VALUE) {
                    return Result.REJECTED;
                }
                player.changeExperience(xp, creative, health);
            }
            product.stackSize = existing + moved;
            source.withdraw(moved);
            destination.setInventorySlotContents(index, product);
            source.markDirty();
            destination.markDirty();
            return new Result(moved, xp, player == null && xp > 0 ? new OrbRelease(source, xp) : null);
        }
    }

    public static final class Result {

        private static final Result REJECTED = new Result(0, 0, null);

        public final int moved;
        public final int experience;
        public final OrbRelease orb;

        private Result(int moved, int experience, OrbRelease orb) {
            this.moved = moved;
            this.experience = experience;
            this.orb = orb;
        }
    }

    /** DIFF-P-021: the world adapter must consume this event only once, after successful insertion. */
    public static final class OrbRelease {

        public final double x;
        public final double y;
        public final double z;
        public final double velocityMultiplier = .2;
        public final int experience;

        private OrbRelease(HeatFurnace source, int xp) {
            x = source.xCoord + .5 + source.front().offsetX;
            y = source.yCoord + .5;
            z = source.zCoord + .5 + source.front().offsetZ;
            experience = xp;
        }
    }
}
