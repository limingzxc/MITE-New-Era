package com.github.limingzxc.mitenewera.testing.client;

import java.util.UUID;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.ContainerFurnace;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.profiler.Profiler;
import net.minecraft.tileentity.TileEntityFurnace;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.IChatComponent;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.WorldEvent;

import com.github.limingzxc.mitenewera.content.R196ContentItems;
import com.github.limingzxc.mitenewera.core.LaunchMode;
import com.mojang.authlib.GameProfile;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Native client prediction in an isolated remote world, without a server, socket or installed game world. */
@SideOnly(Side.CLIENT)
public final class FurnaceOutputPickupClientCheck {

    private FurnaceOutputPickupClientCheck() {}

    public static void verify() {
        Minecraft minecraft = Minecraft.getMinecraft();
        WorldClient activeWorld = minecraft.theWorld;
        EntityPlayer activePlayer = minecraft.thePlayer;
        NetworkManager network = new NetworkManager(true);
        NetHandlerPlayClient handler = new NetHandlerPlayClient(minecraft, null, network);
        WorldClient world = new WorldClient(
            handler,
            new WorldSettings(0L, WorldSettings.GameType.SURVIVAL, false, false, WorldType.DEFAULT),
            0,
            EnumDifficulty.NORMAL,
            new Profiler());
        try {
            require(world.isRemote && !network.isChannelOpen(), "Prediction fixture must be remote and disconnected");
            EntityPlayer player = new EntityPlayer(world, new GameProfile(UUID.randomUUID(), "MNEClientFurnace")) {

                @Override
                public void addChatMessage(IChatComponent message) {}

                @Override
                public boolean canCommandSenderUseCommand(int permissionLevel, String command) {
                    return false;
                }

                @Override
                public ChunkCoordinates getPlayerCoordinates() {
                    return new ChunkCoordinates(8, 65, 8);
                }
            };
            verifyPickup(player, 7, 3, 0, 8, 2);
            verifyPickup(player, 3, 5, 1, 6, 2);
            verifyPickup(player, 7, 5, 1, 8, 4);
            verifyPickup(player, 8, 3, 0, 8, 3);
            // Neither smoke test starts a camp world. Survival still owns the timed crafting grid.
            verifyNativeSmelting(new ItemStack(Blocks.sand), new ItemStack(Blocks.glass));
            verifyNativeSmelting(new ItemStack(Blocks.sand, 1, 1), new ItemStack(Blocks.glass));
            verifyNativeSmelting(new ItemStack(Items.clay_ball), new ItemStack(Items.brick));
            for (int wood = 0; wood <= 5; wood++) {
                player.inventoryContainer.getSlot(1)
                    .putStack(new ItemStack(wood < 4 ? Blocks.log : Blocks.log2, 1, wood % 4));
                verifyWoodResult(player, new ItemStack(Blocks.planks, 4, wood), wood);
                player.inventoryContainer.getSlot(1)
                    .putStack(new ItemStack(Blocks.planks, 1, wood));
                player.inventoryContainer.getSlot(3)
                    .putStack(new ItemStack(Blocks.planks));
                verifyWoodResult(player, new ItemStack(Items.stick, 4), wood);
                player.inventoryContainer.getSlot(3)
                    .putStack(null);
            }
        } finally {
            MinecraftForge.EVENT_BUS.post(new WorldEvent.Unload(world));
            handler.cleanup();
        }
        require(
            minecraft.theWorld == activeWorld && minecraft.thePlayer == activePlayer,
            "Prediction fixture changed Minecraft's active world or player");
        require(!network.isChannelOpen(), "Prediction fixture unexpectedly opened a network connection");
    }

    private static void verifyWoodResult(EntityPlayer player, ItemStack nativeResult, int wood) {
        ItemStack actual = player.inventoryContainer.getSlot(0)
            .getStack();
        if (LaunchMode.survival()) {
            require(actual == null, "Instant survival crafting bypass for " + nativeResult + " wood " + wood);
        } else {
            require(
                ItemStack.areItemStacksEqual(actual, nativeResult),
                "Lost native recipe for " + nativeResult + " wood " + wood);
        }
    }

    private static void verifyNativeSmelting(ItemStack input, ItemStack output) {
        TileEntityFurnace furnace = new TileEntityFurnace();
        furnace.setInventorySlotContents(0, input);
        furnace.smeltItem();
        require(
            furnace.getStackInSlot(0) == null && ItemStack.areItemStacksEqual(output, furnace.getStackInSlot(2)),
            "Ordinary client lost vanilla smelting recipe for " + output);
    }

    private static void verifyPickup(EntityPlayer player, int cursorCount, int outputCount, int button,
        int expectedCursor, int expectedOutput) {
        TileEntityFurnace furnace = new TileEntityFurnace();
        ItemStack original = stack(outputCount);
        furnace.setInventorySlotContents(2, original.copy());
        ItemStack cursor = stack(cursorCount);
        player.inventory.setItemStack(cursor);
        ContainerFurnace container = new ContainerFurnace(player.inventory, furnace);
        ItemStack returned = container.slotClick(2, button, 0, player);
        require(
            returned != null && ItemStack.areItemStacksEqual(original, returned),
            "Client slotClick return differs from pre-click output");
        require(
            player.inventory.getItemStack() == cursor && ItemStack.areItemStacksEqual(stack(expectedCursor), cursor),
            "Client cursor differs from authoritative furnace pickup expectation");
        ItemStack remainder = furnace.getStackInSlot(2);
        require(
            remainder != null && ItemStack.areItemStacksEqual(stack(expectedOutput), remainder),
            "Client furnace remainder differs from authoritative expectation");
        require(
            cursor.stackSize + remainder.stackSize == cursorCount + outputCount,
            "Client prediction lost or duplicated copper ingots");
        require(cursor.stackSize <= 8 && remainder.stackSize <= 8, "Client prediction produced oversized ingot stack");
        returned.getTagCompound()
            .setString("fixture", "changed-return");
        cursor.getTagCompound()
            .setString("fixture", "changed-cursor");
        require(
            "client-prediction".equals(
                remainder.getTagCompound()
                    .getString("fixture")),
            "Client prediction shares persistent tags between cursor/return/output");
    }

    private static ItemStack stack(int count) {
        ItemStack stack = new ItemStack(R196ContentItems.copperIngot(), count);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("fixture", "client-prediction");
        stack.setTagCompound(tag);
        return stack;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
