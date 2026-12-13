package com.github.limingzxc.mitenewera.content;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.PacketBuffer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.world.BlockEvent.HarvestDropsEvent;

import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

/** Real item serialization, containers, placement and native silk harvest on a disposable server-world site. */
public final class GravelItemMetadataHostCheck implements HostRuleCheck {

    private static final int X = 48;
    private static final int Y = 240;
    private static final int Z = 48;

    @Override
    public String id() {
        return "C01-05-gravel-item-metadata";
    }

    @Override
    public void verify(HostTestContext context) throws Exception {
        require(context.getWorld() instanceof WorldServer, "A real server world is required");
        WorldServer world = (WorldServer) context.getWorld();
        Item gravel = Item.getItemFromBlock(Blocks.gravel);
        require(gravel instanceof ItemBlock && gravel.getHasSubtypes(), "Gravel must retain item subtypes");
        require(gravel.getItemStackLimit() == 64, "Gravel stack limit changed");
        for (int metadata = 0; metadata <= 2; metadata++) {
            int expected = metadata == 2 ? 2 : 0;
            require(gravel.getMetadata(metadata) == expected, "Gravel item placement metadata differs");
            require(Blocks.gravel.damageDropped(metadata) == expected, "Gravel dropped metadata differs");
        }
        require(
            Item.getItemFromBlock(Blocks.stone)
                .getMetadata(2) == 0,
            "Unrelated Item metadata was changed");
        require(Blocks.stone.damageDropped(2) == 0, "Unrelated block dropped metadata was changed");
        require(Blocks.wool.damageDropped(7) == 7, "Existing subtype block metadata was changed");
        verifyFlint();
        verifySerialization(new ItemStack(gravel, 64, 0));
        verifySerialization(new ItemStack(gravel, 64, 2));
        verifySubtypeTransfers(gravel);
        verifyWorldPaths(world, (ItemBlock) gravel);
    }

    private static void verifyFlint() throws Exception {
        require(Items.flint.getItemStackLimit() == 16, "Expected sourced complete-flint stack limit 16");
        ItemStack original = new ItemStack(Items.flint, 16);
        require(original.getMaxStackSize() == 16, "Flint ItemStack limit differs from 16");
        verifySerialization(original);
        for (boolean intoChest : new boolean[] { false, true }) {
            InventoryBasic player = new InventoryBasic("C01-05 flint inventory", false, 36);
            InventoryBasic chest = new InventoryBasic("C01-05 flint chest", false, 27);
            InventoryBasic source = intoChest ? player : chest;
            InventoryBasic destination = intoChest ? chest : player;
            source.setInventorySlotContents(0, original.copy());
            destination.setInventorySlotContents(0, new ItemStack(Items.flint, 15));
            ItemStack returned = new ContainerChest(player, chest).transferStackInSlot(null, intoChest ? 54 : 0);
            requireEqual(original, returned, "Flint shift return");
            require(source.getStackInSlot(0) == null, "Flint shift retained source");
            require(destination.getStackInSlot(0).stackSize == 16, "Flint shift did not fill to 16");
            require(count(destination, Items.flint, -1, 16) == 31, "Flint shift lost or duplicated 16+15");
        }
        InventoryBasic player = new InventoryBasic("C01-05 full flint inventory", false, 36);
        InventoryBasic chest = new InventoryBasic("C01-05 rejected flint", false, 27);
        for (int slot = 0; slot < 36; slot++) {
            player.setInventorySlotContents(slot, original.copy());
        }
        chest.setInventorySlotContents(0, original.copy());
        require(
            new ContainerChest(player, chest).transferStackInSlot(null, 0) == null,
            "Full flint inventory accepted");
        requireEqual(original, chest.getStackInSlot(0), "Rejected flint source");
        require(count(player, Items.flint, -1, 16) == 576, "Rejected flint changed full inventory");
    }

    private static void verifySerialization(ItemStack source) throws Exception {
        source = source.copy();
        source.setTagCompound(new NBTTagCompound());
        source.getTagCompound()
            .setString("fixture", "C01-05");
        requireEqual(source, ItemStack.loadItemStackFromNBT(source.writeToNBT(new NBTTagCompound())), "Stack NBT");
        TileEntityChest chest = new TileEntityChest();
        chest.setInventorySlotContents(0, source.copy());
        NBTTagCompound data = new NBTTagCompound();
        chest.writeToNBT(data);
        TileEntityChest loaded = new TileEntityChest();
        loaded.readFromNBT(data);
        requireEqual(source, loaded.getStackInSlot(0), "Chest NBT");
        ByteBuf bytes = Unpooled.buffer();
        try {
            PacketBuffer packet = new PacketBuffer(bytes);
            packet.writeItemStackToBuffer(source);
            requireEqual(source, packet.readItemStackFromBuffer(), "PacketBuffer");
            require(!packet.isReadable(), "PacketBuffer retained bytes");
        } finally {
            bytes.release();
        }
    }

    private static void verifySubtypeTransfers(Item gravel) {
        for (boolean intoChest : new boolean[] { false, true }) {
            InventoryBasic player = new InventoryBasic("C01-05 gravel inventory", false, 36);
            InventoryBasic chest = new InventoryBasic("C01-05 gravel chest", false, 27);
            InventoryBasic source = intoChest ? player : chest;
            InventoryBasic destination = intoChest ? chest : player;
            source.setInventorySlotContents(0, new ItemStack(gravel, 64, 2));
            destination.setInventorySlotContents(0, new ItemStack(gravel, 63, 0));
            ItemStack returned = new ContainerChest(player, chest).transferStackInSlot(null, intoChest ? 54 : 0);
            requireEqual(new ItemStack(gravel, 64, 2), returned, "Gravel shift return");
            require(source.getStackInSlot(0) == null, "Gravel shift retained source");
            requireEqual(new ItemStack(gravel, 63, 0), destination.getStackInSlot(0), "Distinct gravel subtype merged");
            require(count(destination, gravel, 0, 64) == 63, "Ordinary gravel count changed");
            require(count(destination, gravel, 2, 64) == 64, "Nether gravel count changed");
        }
        InventoryBasic player = new InventoryBasic("C01-05 full ordinary gravel", false, 36);
        InventoryBasic chest = new InventoryBasic("C01-05 rejected nether gravel", false, 27);
        for (int slot = 0; slot < 36; slot++) {
            player.setInventorySlotContents(slot, new ItemStack(gravel, 63, 0));
        }
        chest.setInventorySlotContents(0, new ItemStack(gravel, 1, 2));
        require(
            new ContainerChest(player, chest).transferStackInSlot(null, 0) == null,
            "Distinct subtype filled 0-stack");
        requireEqual(new ItemStack(gravel, 1, 2), chest.getStackInSlot(0), "Rejected subtype source");
        require(count(player, gravel, 0, 64) == 2268, "Rejected subtype changed destination");
    }

    private static int count(InventoryBasic inventory, Item item, int metadata, int limit) {
        int count = 0;
        for (int slot = 0; slot < inventory.getSizeInventory(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack == null) continue;
            require(
                stack.getItem() == item && stack.stackSize > 0 && stack.stackSize <= limit,
                "Invalid transfer stack");
            if (metadata < 0 || stack.getItemDamage() == metadata) count += stack.stackSize;
        }
        return count;
    }

    private static void verifyWorldPaths(WorldServer world, ItemBlock gravel) {
        world.getChunkFromBlockCoords(X, Z);
        require(
            world.getTileEntity(X, Y, Z) == null && world.getTileEntity(X, Y - 1, Z) == null,
            "Occupied fixture site");
        Block previous = world.getBlock(X, Y, Z);
        int previousMetadata = world.getBlockMetadata(X, Y, Z);
        Block previousSupport = world.getBlock(X, Y - 1, Z);
        int previousSupportMetadata = world.getBlockMetadata(X, Y - 1, Z);
        boolean tileDrops = world.getGameRules()
            .getGameRuleBooleanValue("doTileDrops");
        EntityPlayerMP player = new EntityPlayerMP(
            MinecraftServer.getServer(),
            world,
            new GameProfile(UUID.randomUUID(), "MNEGravelCheck"),
            new ItemInWorldManager(world));
        player.setPosition(X + 2.5D, Y, Z + 0.5D);
        Observer observer = new Observer(world, player);
        MinecraftForge.EVENT_BUS.register(observer);
        try {
            world.getGameRules()
                .setOrCreateGameRule("doTileDrops", "true");
            require(
                world.setBlock(X, Y - 1, Z, Blocks.stone, 0, 2) || world.getBlock(X, Y - 1, Z) == Blocks.stone,
                "Could not establish support");
            for (int metadata = 0; metadata <= 2; metadata++) {
                world.setBlockToAir(X, Y, Z);
                ItemStack stack = new ItemStack(gravel, 2, metadata);
                require(gravel.onItemUse(stack, player, world, X, Y - 1, Z, 1, 0.5F, 1.0F, 0.5F), "Placement refused");
                require(world.getBlock(X, Y, Z) == Blocks.gravel, "Placement did not create gravel");
                int expected = metadata == 2 ? 2 : 0;
                require(world.getBlockMetadata(X, Y, Z) == expected, "Placement lost/forged gravel subtype");
                require(stack.stackSize == 1 && stack.getItemDamage() == metadata, "Placement consumption changed");
                require(Blocks.gravel.getDamageValue(world, X, Y, Z) == expected, "Picked damage lost subtype");
            }
            world.setBlockToAir(X, Y, Z);
            ItemStack refused = new ItemStack(gravel, 2, 2);
            require(world.isAirBlock(X, 255, Z), "Build-height refusal site must be air");
            require(!gravel.onItemUse(refused, player, world, X, 255, Z, 1, 0.5F, 1.0F, 0.5F), "Build-height bypass");
            require(refused.stackSize == 2 && world.isAirBlock(X, 255, Z), "Refused placement consumed/placed");
            ItemStack empty = new ItemStack(gravel, 0, 2);
            require(!gravel.onItemUse(empty, player, world, X, Y - 1, Z, 1, 0.5F, 1.0F, 0.5F), "Empty stack placed");
            require(empty.stackSize == 0 && world.isAirBlock(X, Y, Z), "Empty placement changed state");

            ItemStack silkTool = new ItemStack(Items.diamond_shovel);
            silkTool.addEnchantment(Enchantment.silkTouch, 1);
            player.inventory.setInventorySlotContents(player.inventory.currentItem, silkTool);
            for (int metadata = 0; metadata <= 2; metadata++) {
                world.setBlock(X, Y, Z, Blocks.gravel, metadata, 2);
                require(world.getBlockMetadata(X, Y, Z) == metadata, "Could not establish harvest metadata");
                require(
                    Blocks.gravel.getDamageValue(world, X, Y, Z) == (metadata == 2 ? 2 : 0),
                    "Pick metadata differs");
                world.setBlockToAir(X, Y, Z);
                observer.reset();
                Blocks.gravel.harvestBlock(world, player, X, Y, Z, metadata);
                require(
                    observer.harvestEvents == 1 && observer.silk && observer.harvestMetadata == metadata,
                    "Native silk harvesting event changed");
                require(
                    observer.eventDrops.size() == 1 && observer.spawned.size() == 1,
                    "Silk did not yield exactly one item");
                ItemStack expected = new ItemStack(gravel, 1, metadata == 2 ? 2 : 0);
                requireEqual(expected, observer.eventDrops.get(0), "Silk event item");
                requireEqual(expected, observer.spawned.get(0), "Silk spawned item");
            }
            observer.reset();
            world.getGameRules()
                .setOrCreateGameRule("doTileDrops", "false");
            Blocks.gravel.harvestBlock(world, player, X, Y, Z, 2);
            require(
                observer.harvestEvents == 1 && observer.spawned.isEmpty(),
                "doTileDrops no longer suppresses spawn");
            List<ItemStack> flint = Blocks.gravel.getDrops(world, X, Y, Z, 2, 3);
            require(flint.size() == 1, "Native fortune3 candidate count changed");
            requireEqual(new ItemStack(Items.flint, 1, 0), flint.get(0), "Native flint inherited gravel metadata");
        } finally {
            MinecraftForge.EVENT_BUS.unregister(observer);
            world.getGameRules()
                .setOrCreateGameRule("doTileDrops", Boolean.toString(tileDrops));
            world.setBlock(X, Y, Z, previous, previousMetadata, 2);
            world.setBlock(X, Y - 1, Z, previousSupport, previousSupportMetadata, 2);
        }
    }

    public static final class Observer {

        private final WorldServer world;
        private final EntityPlayerMP player;
        private final List<ItemStack> eventDrops = new ArrayList<ItemStack>();
        private final List<ItemStack> spawned = new ArrayList<ItemStack>();
        private int harvestEvents;
        private int harvestMetadata;
        private boolean silk;

        private Observer(WorldServer world, EntityPlayerMP player) {
            this.world = world;
            this.player = player;
        }

        private void reset() {
            eventDrops.clear();
            spawned.clear();
            harvestEvents = 0;
            harvestMetadata = -1;
            silk = false;
        }

        @SubscribeEvent
        public void onHarvest(HarvestDropsEvent event) {
            if (event.world != world || event.x != X
                || event.y != Y
                || event.z != Z
                || event.block != Blocks.gravel
                || event.harvester != player) return;
            harvestEvents++;
            harvestMetadata = event.blockMetadata;
            silk = event.isSilkTouching;
            for (ItemStack stack : event.drops) eventDrops.add(stack.copy());
        }

        @SubscribeEvent
        public void onEntityJoin(EntityJoinWorldEvent event) {
            if (event.world != world || !(event.entity instanceof EntityItem)
                || (int) Math.floor(event.entity.posX) != X
                || (int) Math.floor(event.entity.posY) != Y
                || (int) Math.floor(event.entity.posZ) != Z) return;
            spawned.add(
                ((EntityItem) event.entity).getEntityItem()
                    .copy());
            event.setCanceled(true);
        }
    }

    private static void requireEqual(ItemStack expected, ItemStack actual, String path) {
        require(
            actual != null && ItemStack.areItemStacksEqual(expected, actual),
            path + " changed item/count/meta/tag");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
