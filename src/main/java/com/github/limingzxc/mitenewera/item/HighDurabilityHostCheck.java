package com.github.limingzxc.mitenewera.item;

import java.util.UUID;

import net.minecraft.command.CommandException;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.PacketBuffer;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.IChatComponent;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;

import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

/** Real registered-stack, Minecraft serialization and isolated container assertions. */
public final class HighDurabilityHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "A02-01-item-adapter";
    }

    @Override
    public void verify(HostTestContext context) throws Exception {
        HighDurabilityItem item = HighDurabilityTestItems.sample();
        int[] boundaries = { 0, 1, 32767, 32768, 65535, 76800, 268800, Integer.MAX_VALUE };
        for (int damage : boundaries) {
            ItemStack stack = sample(item, damage);
            ItemStack loaded = ItemStack.loadItemStackFromNBT(stack.writeToNBT(new NBTTagCompound()));
            requireSameValue(stack, loaded, "ItemStack NBT at damage=" + damage);
            verifyPacketBuffer(stack);
            HighDurabilityPacketChecks.verify(stack);
        }

        ItemStack original = sample(item, 65535);
        ItemStack copied = original.copy();
        requireSameValue(original, copied, "copy");
        copied.getTagCompound()
            .setString("quality", "changed");
        require(
            "fine".equals(
                original.getTagCompound()
                    .getString("quality")),
            "copy must deep-copy tags");

        ItemStack splitSource = original.copy();
        ItemStack split = splitSource.splitStack(1);
        require(splitSource.stackSize + split.stackSize == 1, "split must conserve the single tool");
        requireSameValue(original, split, "split");
        split.setItemDamage(32768);
        require(splitSource.getItemDamage() == 65535, "split must deep-copy damage NBT");

        verifyChestSave(original);
        verifyContainerTransfer(original);
        if (context.getWorld() == null) throw new AssertionError("A02 requires a real world for dropped-entity NBT");
        EntityItem dropped = new EntityItem(context.getWorld(), 0, 80, 0, original.copy());
        NBTTagCompound entityData = new NBTTagCompound();
        dropped.writeToNBT(entityData);
        EntityItem loadedDrop = new EntityItem(context.getWorld());
        loadedDrop.readFromNBT(entityData);
        requireSameValue(original, loadedDrop.getEntityItem(), "dropped EntityItem NBT");
        if (Boolean.getBoolean("mitenewera.runHostTests")) {
            verifyCommand((WorldServer) context.getWorld(), false);
            verifyCommand((WorldServer) context.getWorld(), true);
        }
    }

    private static void verifyCommand(WorldServer world, boolean creative) {
        Recipient player = new Recipient(world);
        player.capabilities.isCreativeMode = creative;
        ItemStack[] slots = player.inventory.mainInventory;
        require(slots.length == 36, "Expected a standard inventory");
        for (int i = 0; i < slots.length; i++) slots[i] = new ItemStack(Blocks.stone, 64);
        HighDurabilitySampleCommand command = new HighDurabilitySampleCommand();
        String[] args = { "268800", "7" };
        try {
            command.processCommand(player, args);
            throw new AssertionError("Full inventory reported a successful diagnostic grant");
        } catch (CommandException full) {
            require(
                full.getMessage()
                    .contains("Inventory full"),
                "Unexpected command rejection");
        }
        require(player.messages == 0, "Reported success on full inventory");
        for (ItemStack slot : slots) requireStone(slot);
        slots[35] = null;
        command.processCommand(player, args);
        require(player.messages == 1, "Expected one diagnostic grant message");
        ItemStack expected = HighDurabilityTestItems.sample()
            .createStack(1, 7);
        expected.setItemDamage(268800);
        requireSameValue(expected, slots[35], "Single available slot");
        for (int i = 0; i < 35; i++) requireStone(slots[i]);
    }

    private static void requireStone(ItemStack stack) {
        require(
            stack != null && stack.getItem() == Item.getItemFromBlock(Blocks.stone)
                && stack.stackSize == 64
                && stack.getItemDamage() == 0
                && !stack.hasTagCompound(),
            "Filler changed");
    }

    private static final class Recipient extends FakePlayer {

        private int messages;

        Recipient(WorldServer world) {
            super(world, new GameProfile(UUID.randomUUID(), "MNERecipient"));
        }

        @Override
        public void addChatMessage(IChatComponent message) {
            require(
                message.getUnformattedText()
                    .contains("damage=268800, aux=7"),
                "Wrong success message");
            messages++;
        }
    }

    private static ItemStack sample(HighDurabilityItem item, int damage) {
        ItemStack stack = item.createStack(1, 7);
        stack.setItemDamage(damage);
        stack.getTagCompound()
            .setString("quality", "fine");
        stack.getTagCompound()
            .setBoolean("artifact", true);
        stack.getTagCompound()
            .setString("A02Fixture", "persistent-extra-tag");
        return stack;
    }

    private static void verifyPacketBuffer(ItemStack stack) throws Exception {
        ByteBuf bytes = Unpooled.buffer();
        try {
            PacketBuffer packet = new PacketBuffer(bytes);
            packet.writeItemStackToBuffer(stack);
            int start = packet.readerIndex();
            require(
                packet.readShort() == Item.getIdFromItem(stack.getItem()),
                "PacketBuffer must write the registered item id");
            require(packet.readByte() == 1, "packet count must remain one");
            require(packet.readShort() == 7, "PacketBuffer must write raw aux, not real damage");
            packet.readerIndex(start);
            requireSameValue(stack, packet.readItemStackFromBuffer(), "PacketBuffer");
            require(!packet.isReadable(), "PacketBuffer must consume the complete stack");
        } finally {
            bytes.release();
        }
    }

    private static void verifyChestSave(ItemStack original) {
        TileEntityChest chest = new TileEntityChest();
        chest.setInventorySlotContents(0, original.copy());
        NBTTagCompound save = new NBTTagCompound();
        chest.writeToNBT(save);
        TileEntityChest loaded = new TileEntityChest();
        loaded.readFromNBT(save);
        requireSameValue(original, loaded.getStackInSlot(0), "TileEntityChest NBT");
    }

    private static void verifyContainerTransfer(ItemStack original) {
        InventoryBasic upper = new InventoryBasic("A02 isolated player slots", false, 36);
        InventoryBasic lower = new InventoryBasic("A02 isolated chest", false, 27);
        lower.setInventorySlotContents(0, original.copy());
        ContainerChest container = new ContainerChest(upper, lower);
        // Vanilla ContainerChest.transferStackInSlot only uses its own slots;
        // passing null ensures this fixture never acquires a real player's inventory.
        ItemStack moved = container.transferStackInSlot(null, 0);
        requireSameValue(original, moved, "ContainerChest shift-click result");
        require(lower.getStackInSlot(0) == null, "source container slot must be empty after transfer");
        int count = 0;
        for (int slot = 0; slot < upper.getSizeInventory(); slot++) {
            ItemStack candidate = upper.getStackInSlot(slot);
            if (candidate != null) {
                requireSameValue(original, candidate, "ContainerChest transferred value");
                count += candidate.stackSize;
            }
        }
        require(count == 1, "ContainerChest transfer must conserve the tool");
    }

    static void requireSameValue(ItemStack expected, ItemStack actual, String path) {
        require(actual != null, path + ": registered item must reload");
        require(expected.getItem() == actual.getItem(), path + ": item identity changed");
        require(expected.stackSize == actual.stackSize, path + ": count changed");
        require(expected.getItemDamage() == actual.getItemDamage(), path + ": real damage changed");
        require(ItemStack.areItemStacksEqual(expected, actual), path + ": raw aux or persistent tags changed");
        require(
            expected.writeToNBT(new NBTTagCompound())
                .equals(actual.writeToNBT(new NBTTagCompound())),
            path + ": persistent stack representation changed");
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
