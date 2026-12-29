package com.github.limingzxc.mitenewera.content;

import net.minecraft.init.Items;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.item.Item;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.PacketBuffer;
import net.minecraft.tileentity.TileEntityChest;

import com.github.limingzxc.mitenewera.MiteNewEra;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;

import cpw.mods.fml.common.registry.GameRegistry;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

/** Registered materials through native serialization and isolated vanilla inventory transfers. */
public final class R196ContentItemsHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "C01-03-copper-material-items";
    }

    @Override
    public void verify(HostTestContext context) throws Exception {
        Item ingot = R196ContentItems.copperIngot();
        Item nugget = R196ContentItems.copperNugget();
        verifyMaterial("copper_ingot", ingot, 8);
        verifyMaterial("copper_nugget", nugget, 64);
        require(ingot != nugget, "Copper ingot and nugget must have distinct item identities");
        R196ContentItems.register();
        require(ingot == R196ContentItems.copperIngot(), "Repeated registration replaced copper ingot");
        require(nugget == R196ContentItems.copperNugget(), "Repeated registration replaced copper nugget");
        require(GameRegistry.findItem(MiteNewEra.MODID, "red_apple") == null, "Unresolved apple item was registered");
        require(GameRegistry.findItem(MiteNewEra.MODID, "bread") == null, "Unresolved bread item was registered");
        require(
            GameRegistry.findItem(MiteNewEra.MODID, "copper_pickaxe") == EarlyContent.PICK && EarlyContent.PICK != ingot
                && EarlyContent.PICK != nugget,
            "C01-06 tool must have its own registration outside the ordinary material map");
    }

    private static void verifyMaterial(String name, Item item, int limit) throws Exception {
        require(GameRegistry.findItem(MiteNewEra.MODID, name) == item, "Wrong FML registration: " + name);
        require(
            (MiteNewEra.MODID + ":" + name).equals(Item.itemRegistry.getNameForObject(item)),
            "Wrong persisted registry name: " + name);
        require(item.getItemStackLimit() == limit, "Wrong independent stack limit: " + name);
        require(!item.isDamageable() && !(item instanceof ItemFood), "Material became a tool or food: " + name);
        ItemStack stack = tagged(item, limit, "C01-03-persistent-tag");
        require(stack.getMaxStackSize() == limit, "ItemStack disagrees about stack limit");
        verifySerialization(stack);
        verifyCopyAndSplit(stack);
        verifyTransfers(item, limit, false);
        verifyTransfers(item, limit, true);
        verifyFullInventory(item, limit);
        verifyDifferentTags(item, limit);
    }

    private static void verifySerialization(ItemStack stack) throws Exception {
        requireEqual(stack, ItemStack.loadItemStackFromNBT(stack.writeToNBT(new NBTTagCompound())), "ItemStack NBT");
        TileEntityChest chest = new TileEntityChest();
        chest.setInventorySlotContents(0, stack.copy());
        NBTTagCompound data = new NBTTagCompound();
        chest.writeToNBT(data);
        TileEntityChest loaded = new TileEntityChest();
        loaded.readFromNBT(data);
        requireEqual(stack, loaded.getStackInSlot(0), "Chest NBT");
        ByteBuf bytes = Unpooled.buffer();
        try {
            PacketBuffer packet = new PacketBuffer(bytes);
            packet.writeItemStackToBuffer(stack);
            requireEqual(stack, packet.readItemStackFromBuffer(), "PacketBuffer");
            require(!packet.isReadable(), "PacketBuffer left unread material stack bytes");
        } finally {
            bytes.release();
        }
    }

    private static void verifyCopyAndSplit(ItemStack original) {
        ItemStack source = original.copy();
        ItemStack split = source.splitStack(1);
        require(source.stackSize + split.stackSize == original.stackSize, "Split changed total quantity");
        split.getTagCompound()
            .setString("fixture", "changed-split");
        source.getTagCompound()
            .setString("fixture", "changed-copy");
        require(
            "C01-03-persistent-tag".equals(
                original.getTagCompound()
                    .getString("fixture")),
            "Copy/split shared tags with the original");
        require(
            "changed-copy".equals(
                source.getTagCompound()
                    .getString("fixture")),
            "Split shared tags with its source");
        require(
            "changed-split".equals(
                split.getTagCompound()
                    .getString("fixture")),
            "Changing the source also changed the split tag");
    }

    private static void verifyTransfers(Item item, int limit, boolean intoChest) {
        InventoryBasic player = new InventoryBasic("C01-03 isolated player slots", false, 36);
        InventoryBasic chest = new InventoryBasic("C01-03 isolated chest", false, 27);
        InventoryBasic source = intoChest ? player : chest;
        InventoryBasic destination = intoChest ? chest : player;
        source.setInventorySlotContents(0, new ItemStack(item, limit));
        destination.setInventorySlotContents(0, new ItemStack(item, limit - 1));
        ContainerChest container = new ContainerChest(player, chest);
        // Chest slots 0..26; player main slots 9..35 then hotbar slots 0..8.
        ItemStack moved = container.transferStackInSlot(null, intoChest ? 54 : 0);
        require(moved != null && moved.stackSize == limit, "Shift transfer did not report the source stack");
        require(source.getStackInSlot(0) == null, "Shift transfer left a consumed source stack");
        require(destination.getStackInSlot(0).stackSize == limit, "Shift transfer failed to fill the partial stack");
        require(count(destination, item, limit) == 2 * limit - 1, "Shift merge/split did not conserve quantity");
        int occupied = 0;
        for (int slot = 0; slot < destination.getSizeInventory(); slot++) {
            if (destination.getStackInSlot(slot) != null) occupied++;
        }
        require(occupied == 2, "Remainder did not occupy exactly one separate stack");
    }

    private static void verifyFullInventory(Item item, int limit) {
        InventoryBasic player = new InventoryBasic("C01-03 full inventory", false, 36);
        InventoryBasic chest = new InventoryBasic("C01-03 source chest", false, 27);
        for (int slot = 0; slot < player.getSizeInventory(); slot++) {
            player.setInventorySlotContents(slot, new ItemStack(item, limit));
        }
        ItemStack original = new ItemStack(item, limit);
        chest.setInventorySlotContents(0, original.copy());
        require(
            new ContainerChest(player, chest).transferStackInSlot(null, 0) == null,
            "Full inventory accepted a stack");
        requireEqual(original, chest.getStackInSlot(0), "Rejected shift source");
        require(count(player, item, limit) == 36 * limit, "Rejected shift changed destination quantity");
    }

    private static void verifyDifferentTags(Item item, int limit) {
        InventoryBasic player = new InventoryBasic("C01-03 tagged inventory", false, 36);
        InventoryBasic chest = new InventoryBasic("C01-03 tagged chest", false, 27);
        for (int slot = 0; slot < player.getSizeInventory(); slot++) {
            player.setInventorySlotContents(slot, new ItemStack(Items.stick, 64));
        }
        ItemStack existing = tagged(item, limit - 1, "different");
        ItemStack source = tagged(item, 1, "original");
        player.setInventorySlotContents(0, existing.copy());
        chest.setInventorySlotContents(0, source.copy());
        require(new ContainerChest(player, chest).transferStackInSlot(null, 0) == null, "Distinct tags were merged");
        requireEqual(source, chest.getStackInSlot(0), "Distinct-tag source");
        requireEqual(existing, player.getStackInSlot(0), "Distinct-tag destination");
    }

    private static int count(InventoryBasic inventory, Item item, int limit) {
        int total = 0;
        for (int slot = 0; slot < inventory.getSizeInventory(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack == null) continue;
            require(stack.getItem() == item, "Unexpected material identity during transfer");
            require(stack.stackSize > 0 && stack.stackSize <= limit, "Transfer produced an empty or oversized stack");
            total += stack.stackSize;
        }
        return total;
    }

    private static ItemStack tagged(Item item, int count, String marker) {
        ItemStack stack = new ItemStack(item, count);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("fixture", marker);
        stack.setTagCompound(tag);
        return stack;
    }

    private static void requireEqual(ItemStack expected, ItemStack actual, String path) {
        require(actual != null && ItemStack.areItemStacksEqual(expected, actual), path + " changed item/count/tags");
        require(
            expected.writeToNBT(new NBTTagCompound())
                .equals(actual.writeToNBT(new NBTTagCompound())),
            path + " changed persistent representation");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
