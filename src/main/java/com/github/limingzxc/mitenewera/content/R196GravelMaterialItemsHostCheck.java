package com.github.limingzxc.mitenewera.content;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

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

/** The eight ordinary gravel-drop materials in the real registry, serializers and chest container. */
public final class R196GravelMaterialItemsHostCheck implements HostRuleCheck {

    private static final String[] NAMES = { "silver_nugget", "mithril_nugget", "adamantium_nugget", "flint_fragment",
        "obsidian_fragment", "emerald_shard", "diamond_shard", "quartz_shard" };
    private static final int LIMIT = 64;
    private static final String MARKER = "C01-04-persistent-tag";

    @Override
    public String id() {
        return "C01-04-gravel-material-items";
    }

    @Override
    public void verify(HostTestContext context) throws Exception {
        Set<Item> identities = Collections.newSetFromMap(new IdentityHashMap<Item, Boolean>());
        identities.add(R196ContentItems.copperIngot());
        identities.add(R196ContentItems.copperNugget());
        for (String name : NAMES) {
            Item item = R196ContentItems.requireItem(name);
            require(identities.add(item), "Two registered materials share identity: " + name);
            verifyMaterial(name, item);
            R196ContentItems.register();
            require(R196ContentItems.requireItem(name) == item, "Repeated registration replaced " + name);
        }
        require(identities.size() == 10, "Expected ten distinct ordinary material identities including copper");
    }

    private static void verifyMaterial(String name, Item item) throws Exception {
        require(GameRegistry.findItem(MiteNewEra.MODID, name) == item, "Wrong FML material identity: " + name);
        require(
            (MiteNewEra.MODID + ":" + name).equals(Item.itemRegistry.getNameForObject(item)),
            "Wrong persisted registry name: " + name);
        require(item.getItemStackLimit() == LIMIT, "Expected independent stack limit 64: " + name);
        require(
            !item.isDamageable() && !(item instanceof ItemFood),
            "Ordinary material became equipment/food: " + name);
        ItemStack stack = tagged(item, LIMIT, MARKER);
        require(stack.getMaxStackSize() == LIMIT, "ItemStack limit differs from 64: " + name);
        verifySerialization(stack);
        verifyCopyAndSplit(stack);
        verifyTransfers(item, false);
        verifyTransfers(item, true);
        verifyFullInventory(item);
        verifyDifferentTags(item);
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
            require(!packet.isReadable(), "PacketBuffer left unread bytes");
        } finally {
            bytes.release();
        }
    }

    private static void verifyCopyAndSplit(ItemStack original) {
        ItemStack source = original.copy();
        ItemStack split = source.splitStack(1);
        require(source.stackSize == 63 && split.stackSize == 1, "Split did not preserve 64 as 63+1");
        require(
            source.getItem() == original.getItem() && split.getItem() == original.getItem(),
            "Split changed identity");
        require(
            ItemStack.areItemStackTagsEqual(original, source) && ItemStack.areItemStackTagsEqual(original, split),
            "Copy/split failed to preserve tags");
        source.getTagCompound()
            .setString("fixture", "changed-copy");
        split.getTagCompound()
            .setString("fixture", "changed-split");
        require(MARKER.equals(marker(original)), "Copy/split shared tags with the original");
        require("changed-copy".equals(marker(source)), "Changing split changed the source tag");
        require("changed-split".equals(marker(split)), "Changing source changed the split tag");
    }

    private static void verifyTransfers(Item item, boolean intoChest) {
        InventoryBasic player = new InventoryBasic("C01-04 isolated player slots", false, 36);
        InventoryBasic chest = new InventoryBasic("C01-04 isolated chest", false, 27);
        InventoryBasic source = intoChest ? player : chest;
        InventoryBasic destination = intoChest ? chest : player;
        ItemStack original = tagged(item, LIMIT, MARKER);
        source.setInventorySlotContents(0, original.copy());
        destination.setInventorySlotContents(0, tagged(item, LIMIT - 1, MARKER));
        // Chest slots 0..26; player main slots 9..35, then hotbar slots 0..8.
        ItemStack moved = new ContainerChest(player, chest).transferStackInSlot(null, intoChest ? 54 : 0);
        requireEqual(original, moved, "Shift return copy");
        require(source.getStackInSlot(0) == null, "Shift left consumed source items");
        require(destination.getStackInSlot(0).stackSize == LIMIT, "Shift failed to complete partial stack");
        require(count(destination, item) == 127, "Shift merge/split failed to conserve 64+63");
        int occupied = 0;
        for (int slot = 0; slot < destination.getSizeInventory(); slot++) {
            if (destination.getStackInSlot(slot) != null) occupied++;
        }
        require(occupied == 2, "Shift remainder did not occupy exactly one separate stack");
    }

    private static void verifyFullInventory(Item item) {
        InventoryBasic player = new InventoryBasic("C01-04 full inventory", false, 36);
        InventoryBasic chest = new InventoryBasic("C01-04 source chest", false, 27);
        for (int slot = 0; slot < player.getSizeInventory(); slot++) {
            player.setInventorySlotContents(slot, tagged(item, LIMIT, MARKER));
        }
        ItemStack original = tagged(item, LIMIT, MARKER);
        chest.setInventorySlotContents(0, original.copy());
        require(
            new ContainerChest(player, chest).transferStackInSlot(null, 0) == null,
            "Full inventory accepted items");
        requireEqual(original, chest.getStackInSlot(0), "Full-inventory rejection source");
        require(count(player, item) == 2304, "Full-inventory rejection changed 36x64 destination items");
    }

    private static void verifyDifferentTags(Item item) {
        InventoryBasic player = new InventoryBasic("C01-04 tagged inventory", false, 36);
        InventoryBasic chest = new InventoryBasic("C01-04 tagged chest", false, 27);
        for (int slot = 0; slot < player.getSizeInventory(); slot++) {
            player.setInventorySlotContents(slot, new ItemStack(Items.stick, LIMIT));
        }
        ItemStack existing = tagged(item, LIMIT - 1, "different");
        ItemStack source = tagged(item, 1, MARKER);
        player.setInventorySlotContents(0, existing.copy());
        chest.setInventorySlotContents(0, source.copy());
        require(new ContainerChest(player, chest).transferStackInSlot(null, 0) == null, "Distinct tags merged");
        requireEqual(source, chest.getStackInSlot(0), "Distinct-tag rejection source");
        requireEqual(existing, player.getStackInSlot(0), "Distinct-tag rejection destination");
        for (int slot = 1; slot < player.getSizeInventory(); slot++) {
            ItemStack filler = player.getStackInSlot(slot);
            require(
                filler != null && filler.getItem() == Items.stick && filler.stackSize == LIMIT,
                "Distinct-tag rejection changed unrelated inventory items");
        }
    }

    private static int count(InventoryBasic inventory, Item item) {
        int total = 0;
        for (int slot = 0; slot < inventory.getSizeInventory(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack == null) continue;
            require(stack.getItem() == item, "Transfer changed material identity");
            require(stack.stackSize > 0 && stack.stackSize <= LIMIT, "Transfer produced an empty/oversized stack");
            require(MARKER.equals(marker(stack)), "Transfer changed material tag");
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

    private static String marker(ItemStack stack) {
        return stack.hasTagCompound() ? stack.getTagCompound()
            .getString("fixture") : "";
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
