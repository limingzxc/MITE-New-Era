package com.github.limingzxc.mitenewera.item.repair;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.WorldServer;

import com.github.limingzxc.mitenewera.item.repair.AnvilDurabilityRules.Inspection;
import com.github.limingzxc.mitenewera.item.repair.CopperPickaxeRepairAdapter.Preview;
import com.github.limingzxc.mitenewera.item.repair.RepairQuoteRules.Context;

/** E04-07. Server-thread fixture for in-place copper repairs. No vanilla anvil or network hooks. */
final class CopperRepairSession {

    /** One shared, server-owned station. A new state invalidates every outstanding quote on this station. */
    static final class Station {

        private final WorldServer world;
        private final int factor;
        private final int cost;
        private final int numerator;
        private final int denominator;
        private Inspection state;

        Station(WorldServer world, int factor, int damage, int cost, int numerator, int denominator) {
            this.world = world;
            this.factor = factor;
            this.cost = cost;
            this.numerator = numerator;
            this.denominator = denominator;
            this.state = AnvilDurabilityRules.inspect(damage, factor);
        }

        Inspection state() {
            return state;
        }
    }

    static final class Ticket {

        private final Inspection before;
        private final ItemStack tool;
        private final ItemStack material;
        private final NBTTagCompound toolData;
        private final NBTTagCompound materialData;
        private final Preview preview;

        private Ticket(Inspection before, ItemStack tool, ItemStack material, Preview preview) {
            this.before = before;
            this.tool = tool;
            this.material = material;
            this.toolData = tool.copy()
                .writeToNBT(new NBTTagCompound());
            this.materialData = material.copy()
                .writeToNBT(new NBTTagCompound());
            this.preview = preview;
        }

        ItemStack output() {
            return preview.getOutput();
        }
    }

    private final EntityPlayerMP player;
    private final Station station;
    private final int toolSlot;
    private final int materialSlot;
    private Ticket pending;

    CopperRepairSession(EntityPlayerMP player, Station station, int toolSlot, int materialSlot) {
        int size = player.inventory.mainInventory.length;
        if (toolSlot < 0 || toolSlot >= size || materialSlot < 0 || materialSlot >= size || toolSlot == materialSlot) {
            throw new IllegalArgumentException("Two distinct main inventory slots required");
        }
        this.player = player;
        this.station = station;
        this.toolSlot = toolSlot;
        this.materialSlot = materialSlot;
    }

    Ticket preview(Context context) {
        pending = null;
        ItemStack tool = player.inventory.mainInventory[toolSlot];
        ItemStack material = player.inventory.mainInventory[materialSlot];
        Preview result = quote(tool, material, context);
        if (result == null || wear(result) == null) return null;
        pending = new Ticket(station.state, tool, material, result);
        return pending;
    }

    void cancel() {
        pending = null;
    }

    /** Current capability facts come from the server again, independently of the original preview. */
    boolean claim(Ticket ticket, Context context) {
        if (ticket == null || ticket != pending) return false;
        pending = null;
        ItemStack[] inventory = player.inventory.mainInventory;
        if (ticket.before != station.state || inventory[toolSlot] != ticket.tool
            || inventory[materialSlot] != ticket.material
            || !ticket.toolData.equals(ticket.tool.writeToNBT(new NBTTagCompound()))
            || !ticket.materialData.equals(ticket.material.writeToNBT(new NBTTagCompound()))) return false;

        Preview result = quote(ticket.tool, ticket.material, context);
        if (result == null) return false;
        Inspection next = wear(result);
        if (next == null) return false;
        ItemStack output = result.getOutput();
        ItemStack remainder = ticket.material.copy();
        remainder.stackSize -= result.getQuote()
            .getConsumedMaterial();

        // Fixed main inventory cells only. All validation, allocation and host item calls precede publication.
        inventory[toolSlot] = output;
        inventory[materialSlot] = remainder.stackSize == 0 ? null : remainder;
        station.state = next;
        player.inventory.markDirty();
        return true;
    }

    private Preview quote(ItemStack tool, ItemStack material, Context context) {
        if (station.world == null || station.world != player.worldObj
            || station.world.isRemote
            || !player.isEntityAlive()
            || player.capabilities.isCreativeMode
            || context == null
            || context.getAnvilDurabilityFactor() != station.factor
            || tool == null
            || material == null
            || material.stackSize > material.getMaxStackSize()
            || material.hasTagCompound()) return null;
        Preview result = CopperPickaxeRepairAdapter.preview(tool, material, station.cost, context);
        return result.getStatus() == CopperPickaxeRepairAdapter.Status.READY ? result : null;
    }

    private Inspection wear(Preview result) {
        return AnvilToolRepairWear
            .plan(station.state.getDamage(), station.factor, result.getQuote(), station.numerator, station.denominator)
            .orElse(null);
    }
}
