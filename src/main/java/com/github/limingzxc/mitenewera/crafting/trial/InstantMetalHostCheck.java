package com.github.limingzxc.mitenewera.crafting.trial;

import java.util.UUID;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ContainerPlayer;
import net.minecraft.inventory.ContainerWorkbench;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

import com.github.limingzxc.mitenewera.MiteNewEra;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

import cpw.mods.fml.common.eventhandler.Event;

/** D05-05. Exercise the final Forge recipe list through both native crafting containers. */
public final class InstantMetalHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "D05-05-metal-bypass";
    }

    @Override
    public void verify(HostTestContext context) {
        WorldServer world = (WorldServer) context.getWorld();
        GuiCapturePlayer player = new GuiCapturePlayer(world);
        new NetHandlerPlayServer(MinecraftServer.getServer(), new NetworkManager(false), player);
        player.inventory.setInventorySlotContents(0, new ItemStack(Items.apple, 3));
        player.inventory.currentItem = 1;
        for (Container grid : new Container[] { new ContainerPlayer(player.inventory, false, player),
            new ContainerWorkbench(player.inventory, world, 0, 80, 0) }) {
            int size = grid instanceof ContainerPlayer ? 4 : 9;
            for (boolean named : new boolean[] { false, true }) {
                for (int slot = 1; slot <= size; slot++) {
                    reject(player, grid, size, slot, Items.gold_ingot, named);
                    reject(player, grid, size, slot, Item.getItemFromBlock(Blocks.gold_block), named);
                    reject(player, grid, size, slot, Item.getItemFromBlock(Blocks.iron_block), named);
                }
                if (size == 9) {
                    reject(player, grid, size, 0, Items.gold_nugget, named);
                    reject(player, grid, size, 0, Items.gold_ingot, named);
                    reject(player, grid, size, 0, Items.iron_ingot, named);
                }
            }
            control(
                grid,
                size,
                new ItemStack(Blocks.light_weighted_pressure_plate),
                Items.gold_ingot,
                Items.gold_ingot);
            control(
                grid,
                size,
                new ItemStack(Blocks.heavy_weighted_pressure_plate),
                Items.iron_ingot,
                Items.iron_ingot);
            control(grid, size, new ItemStack(Items.redstone, 9), Item.getItemFromBlock(Blocks.redstone_block));
        }
        verifyHandcraftingAccess(world, player);
    }

    private static void verifyHandcraftingAccess(WorldServer world, GuiCapturePlayer player) {
        MinecraftServer server = MinecraftServer.getServer();
        int x = world.getSpawnPoint().posX + server.getSpawnProtectionSize() + 2;
        int y = 249;
        int z = world.getSpawnPoint().posZ;
        if (!world.isAirBlock(x, y, z)) throw new AssertionError("Handcraft test cell is occupied");
        if (!world.setBlock(x, y, z, Blocks.crafting_table)) {
            throw new AssertionError("Could not place handcraft test table");
        }

        try {
            player.setPosition(x + 0.5D, y, z + 0.5D);
            player.setSneaking(false);
            PlayerInteractEvent ordinary = interact(player, world, x, y, z);
            if (ordinary.isCanceled()) throw new AssertionError("Ordinary crafting-table use was canceled");
            Blocks.crafting_table.onBlockActivated(world, x, y, z, player, 1, .5F, .5F, .5F);
            if (player.vanillaWorkbenchOpens != 1 || player.handcraftOpens != 0) {
                throw new AssertionError("Ordinary click did not preserve the vanilla workbench");
            }

            player.setSneaking(true);
            player.inventory.currentItem = 0;
            if (interact(player, world, x, y, z).isCanceled() || player.handcraftOpens != 0) {
                throw new AssertionError("Held apple opened handcrafting");
            }
            player.inventory.currentItem = 1;
            int opensBefore = player.handcraftOpens;
            PlayerInteractEvent sneaking = interact(player, world, x, y, z);
            TrialContainer hand = player.handcraft;
            if (!sneaking.isCanceled() || player.handcraftOpens != opensBefore + 1
                || hand == null
                || !"trial_station".equals(hand.benchId())
                || !hand.canInteractWith(player)
                || player.guiWorld != world
                || player.guiX != x
                || player.guiY != y
                || player.guiZ != z) {
                throw new AssertionError("Sneaking empty-hand use did not open the hand station");
            }

            if (!world.setBlockToAir(x, y, z) || hand.canInteractWith(player)) {
                throw new AssertionError("Removing the table left the hand station usable");
            }
            player.handcraft = null;
            player.openContainer = player.inventoryContainer;
            if (interact(player, world, x, y, z).isCanceled() || player.handcraftOpens != opensBefore + 1) {
                throw new AssertionError("An absent table still opened handcrafting");
            }

            if (!world.setBlock(x, y, z, Blocks.crafting_table)) {
                throw new AssertionError("Could not restore handcraft test table");
            }
            PlayerInteractEvent canceled = new PlayerInteractEvent(
                player,
                PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK,
                x,
                y,
                z,
                1,
                world);
            canceled.setCanceled(true);
            MinecraftForge.EVENT_BUS.post(canceled);
            if (player.handcraftOpens != opensBefore + 1) {
                throw new AssertionError("A canceled interaction opened handcrafting");
            }
            PlayerInteractEvent deniedUse = new PlayerInteractEvent(
                player,
                PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK,
                x,
                y,
                z,
                1,
                world);
            deniedUse.useBlock = Event.Result.DENY;
            MinecraftForge.EVENT_BUS.post(deniedUse);
            if (player.handcraftOpens != opensBefore + 1) {
                throw new AssertionError("A block-denied interaction opened handcrafting");
            }
            player.capabilities.allowEdit = false;
            if (interact(player, world, x, y, z).isCanceled() || player.handcraftOpens != opensBefore + 1) {
                throw new AssertionError("A player without edit permission opened handcrafting");
            }
            player.capabilities.allowEdit = true;

            player.setPosition(x + 5.51D, y + .5D, z + 0.5D);
            if (interact(player, world, x, y, z).isCanceled() || player.handcraftOpens != opensBefore + 1) {
                throw new AssertionError("A distant player opened handcrafting");
            }
        } finally {
            world.setBlockToAir(x, y, z);
        }
    }

    private static PlayerInteractEvent interact(EntityPlayerMP player, WorldServer world, int x, int y, int z) {
        return ForgeEventFactory
            .onPlayerInteract(player, PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK, x, y, z, 1, world);
    }

    /** Slot zero here denotes a full 3x3 input pattern. */
    private static void reject(EntityPlayerMP player, Container grid, int size, int slot, Item item, boolean named) {
        ItemStack input = new ItemStack(item, 2);
        if (named) input.setStackDisplayName("protected");
        for (int i = 1; i <= size; i++) {
            grid.getSlot(i)
                .putStack(slot == 0 || i == slot ? input.copy() : null);
        }
        String scenario = size + " slots, " + input + " at " + slot;
        NBTTagList before = player.inventory.writeToNBT(new NBTTagList());
        for (int mode : new int[] { 0, 1, 2, 4 }) {
            if (grid.getSlot(0)
                .getHasStack()) throw new AssertionError("Instant metal result for " + scenario);
            grid.slotClick(0, mode == 4 ? 1 : 0, mode, player);
            if (grid.getSlot(0)
                .getHasStack() || player.inventory.getItemStack() != null
                || !before.equals(player.inventory.writeToNBT(new NBTTagList()))) {
                throw new AssertionError("Instant output in mode " + mode + " for " + scenario);
            }
            for (int i = 1; i <= size; i++) {
                ItemStack stack = grid.getSlot(i)
                    .getStack();
                if (!ItemStack.areItemStacksEqual(stack, slot == 0 || i == slot ? input : null)) {
                    throw new AssertionError("Changed input " + i + " in mode " + mode + " for " + scenario);
                }
            }
        }
    }

    private static void control(Container grid, int size, ItemStack expected, Item... inputs) {
        for (int i = 1; i <= size; i++) {
            grid.getSlot(i)
                .putStack(i <= inputs.length ? new ItemStack(inputs[i - 1]) : null);
        }
        ItemStack result = grid.getSlot(0)
            .getStack();
        if (!ItemStack.areItemStacksEqual(result, expected)) {
            throw new AssertionError("Lost unrelated recipe for " + expected + " in " + size + " slots");
        }
    }

    private static final class GuiCapturePlayer extends EntityPlayerMP {

        private TrialContainer handcraft;
        private int handcraftOpens;
        private int vanillaWorkbenchOpens;
        private net.minecraft.world.World guiWorld;
        private int guiX;
        private int guiY;
        private int guiZ;

        GuiCapturePlayer(WorldServer world) {
            super(
                MinecraftServer.getServer(),
                world,
                new GameProfile(UUID.randomUUID(), "MNEHandcraft"),
                new ItemInWorldManager(world));
        }

        @Override
        public void openGui(Object mod, int id, net.minecraft.world.World world, int x, int y, int z) {
            if (mod != MiteNewEra.INSTANCE || id != 1) throw new AssertionError("Unexpected handcraft GUI request");
            handcraftOpens++;
            guiWorld = world;
            guiX = x;
            guiY = y;
            guiZ = z;
            handcraft = TrialCrafting.container(this, world, x, y, z);
            if (handcraft != null) openContainer = handcraft;
        }

        @Override
        public void displayGUIWorkbench(int x, int y, int z) {
            vanillaWorkbenchOpens++;
        }
    }
}
