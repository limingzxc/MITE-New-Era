package com.github.limingzxc.mitenewera.inventory;

import java.util.UUID;

import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.inventory.ContainerFurnace;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.tileentity.TileEntityFurnace;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;

import com.github.limingzxc.mitenewera.content.R196ContentItems;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;

/** Real native furnace clicks on isolated inventories; spawned fixture XP is intercepted and cancelled. */
public final class FurnaceOutputPickupHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "C02-01-furnace-output-pickup";
    }

    @Override
    public void verify(HostTestContext context) {
        require(context.getWorld() instanceof WorldServer, "A real server world is required");
        WorldServer world = (WorldServer) context.getWorld();
        EntityPlayerMP player = new EntityPlayerMP(
            MinecraftServer.getServer(),
            world,
            new GameProfile(UUID.randomUUID(), "MNEFurnaceCheck"),
            new ItemInWorldManager(world));
        // XP spawn reaches the event bus only for a loaded chunk. No tile is placed or ticked.
        world.getChunkFromBlockCoords((int) Math.floor(player.posX), (int) Math.floor(player.posZ));
        Observer observer = new Observer(player);
        FMLCommonHandler.instance()
            .bus()
            .register(observer);
        MinecraftForge.EVENT_BUS.register(observer);
        try {
            Item ingot = R196ContentItems.copperIngot();
            verifyPickup(player, observer, ingot, 7, 3, 0, 8, 2);
            verifyPickup(player, observer, ingot, 3, 5, 1, 6, 2);
            verifyPickup(player, observer, ingot, 7, 5, 1, 8, 4);
            verifyPickup(player, observer, ingot, 1, 3, 0, 4, 0);
            verifyPickup(player, observer, ingot, 1, 4, 1, 3, 2);
            verifyPickup(player, observer, ingot, 3, 3, 1, 5, 1);
            verifyPickup(player, observer, R196ContentItems.copperNugget(), 63, 3, 0, 64, 2);
            verifyPickup(player, observer, ingot, 8, 3, 0, 8, 3);
            verifyRejectedMatch(player, observer, tagged(ingot, 2, "other-tag"), tagged(ingot, 3, "fixture"));
            verifyRejectedMatch(player, observer, tagged(Items.stick, 2, "fixture"), tagged(ingot, 3, "fixture"));
            verifyVanillaControls(player, observer, ingot);
            verifyExperience(player, observer);
        } finally {
            MinecraftForge.EVENT_BUS.unregister(observer);
            FMLCommonHandler.instance()
                .bus()
                .unregister(observer);
        }
    }

    private static void verifyPickup(EntityPlayerMP player, Observer observer, Item item, int cursorCount,
        int outputCount, int button, int expectedCursor, int expectedOutput) {
        clear(player);
        TileEntityFurnace furnace = new TileEntityFurnace();
        furnace.setInventorySlotContents(2, tagged(item, outputCount, "fixture"));
        ItemStack cursor = tagged(item, cursorCount, "fixture");
        player.inventory.setItemStack(cursor);
        ItemStack outputBefore = furnace.getStackInSlot(2)
            .copy();
        ContainerFurnace container = new ContainerFurnace(player.inventory, furnace);
        observer.reset();
        ItemStack returned = container.slotClick(2, button, 0, player);
        requireEqual(outputBefore, returned, "slotClick return must preserve the pre-click output");
        require(player.inventory.getItemStack() == cursor, "Partial pickup replaced the existing cursor object");
        requireEqual(tagged(item, expectedCursor, "fixture"), cursor, "Partial pickup cursor");
        requireCount(furnace.getStackInSlot(2), item, expectedOutput, "Partial pickup output");
        if (expectedOutput > 0) {
            requireEqual(tagged(item, expectedOutput, "fixture"), furnace.getStackInSlot(2), "Output tag");
        }
        require(cursorCount + outputCount == count(player, furnace, item), "Partial pickup lost or duplicated items");
        require(observer.smelts == (expectedOutput < outputCount ? 1 : 0), "Pickup callback did not run exactly once");
        require(observer.xp == 0, "Unregistered copper smelting awarded experience");
        returned.getTagCompound()
            .setString("fixture", "changed-return");
        require(
            "fixture".equals(
                cursor.getTagCompound()
                    .getString("fixture")),
            "Return shares cursor NBT");
        if (expectedOutput > 0) {
            cursor.getTagCompound()
                .setString("fixture", "changed-cursor");
            require(
                "fixture".equals(
                    furnace.getStackInSlot(2)
                        .getTagCompound()
                        .getString("fixture")),
                "Cursor and retained output share NBT");
        }
    }

    private static void verifyRejectedMatch(EntityPlayerMP player, Observer observer, ItemStack cursor,
        ItemStack output) {
        clear(player);
        TileEntityFurnace furnace = new TileEntityFurnace();
        furnace.setInventorySlotContents(2, output.copy());
        player.inventory.setItemStack(cursor.copy());
        ContainerFurnace container = new ContainerFurnace(player.inventory, furnace);
        observer.reset();
        for (int button : new int[] { 0, 1 }) {
            requireEqual(output, container.slotClick(2, button, 0, player), "Rejected click return");
            requireEqual(cursor, player.inventory.getItemStack(), "Rejected click cursor");
            requireEqual(output, furnace.getStackInSlot(2), "Rejected click output");
        }
        require(observer.smelts == 0 && observer.xp == 0, "Rejected click ran a pickup callback");
    }

    private static void verifyVanillaControls(EntityPlayerMP player, Observer observer, Item item) {
        clear(player);
        TileEntityFurnace furnace = new TileEntityFurnace();
        furnace.setInventorySlotContents(2, tagged(item, 5, "fixture"));
        ContainerFurnace container = new ContainerFurnace(player.inventory, furnace);
        observer.reset();
        container.slotClick(2, 1, 0, player);
        requireCount(player.inventory.getItemStack(), item, 3, "Vanilla empty-cursor half pickup");
        requireCount(furnace.getStackInSlot(2), item, 2, "Vanilla empty-cursor remainder");
        require(observer.smelts == 1, "Empty-cursor pickup callback changed");

        clear(player);
        furnace = new TileEntityFurnace();
        furnace.setInventorySlotContents(0, tagged(item, 2, "fixture"));
        player.inventory.setItemStack(tagged(item, 3, "fixture"));
        container = new ContainerFurnace(player.inventory, furnace);
        observer.reset();
        container.slotClick(0, 1, 0, player);
        requireCount(player.inventory.getItemStack(), item, 2, "Ordinary input cursor");
        requireCount(furnace.getStackInSlot(0), item, 3, "Ordinary input slot");
        require(observer.smelts == 0, "Input click invoked output callback");

        for (int mode : new int[] { 1, 2 }) {
            clear(player);
            furnace = new TileEntityFurnace();
            furnace.setInventorySlotContents(2, tagged(item, 3, "fixture"));
            player.inventory.setItemStack(tagged(item, 7, "fixture"));
            container = new ContainerFurnace(player.inventory, furnace);
            container.slotClick(2, 0, mode, player);
            requireCount(player.inventory.getItemStack(), item, 7, "Nonordinary mode changed cursor");
            require(furnace.getStackInSlot(2) == null, "Shift/number key did not transfer the whole output");
            require(count(player, furnace, item) == 10, "Shift/number key did not conserve quantity");
        }

        clear(player);
        furnace = new TileEntityFurnace();
        furnace.setInventorySlotContents(2, tagged(item, 3, "fixture"));
        player.inventory.setItemStack(tagged(item, 7, "fixture"));
        container = new ContainerFurnace(player.inventory, furnace);
        observer.reset();
        container.slotClick(-999, 0, 5, player); // Begin vanilla left drag, state becomes 1.
        container.slotClick(2, 0, 0, player); // Vanilla consumes this click solely to cancel the drag.
        requireCount(player.inventory.getItemStack(), item, 7, "Drag cancellation incorrectly picked output");
        requireCount(furnace.getStackInSlot(2), item, 3, "Drag cancellation changed output");
        require(observer.smelts == 0, "Drag cancellation ran a pickup callback");
        container.slotClick(2, 0, 0, player);
        requireCount(player.inventory.getItemStack(), item, 8, "Click after drag cancellation failed");
        requireCount(furnace.getStackInSlot(2), item, 2, "Click after drag cancellation remainder");

        clear(player);
        furnace = new TileEntityFurnace();
        furnace.setInventorySlotContents(2, tagged(item, 3, "fixture"));
        player.inventory.setItemStack(tagged(item, 1, "fixture"));
        container = new ContainerFurnace(player.inventory, furnace) {};
        container.slotClick(2, 1, 0, player);
        requireCount(player.inventory.getItemStack(), item, 4, "Subclass policy was unexpectedly changed");
        require(furnace.getStackInSlot(2) == null, "Subclass no longer uses vanilla whole-stack pickup");
    }

    private static void verifyExperience(EntityPlayerMP player, Observer observer) {
        clear(player);
        require(
            FurnaceRecipes.smelting()
                .func_151398_b(new ItemStack(Items.diamond)) == 1.0F,
            "Diamond XP control must be exactly one per item");
        TileEntityFurnace furnace = new TileEntityFurnace();
        furnace.setInventorySlotContents(2, tagged(Items.diamond, 3, "fixture"));
        player.inventory.setItemStack(tagged(Items.diamond, 63, "fixture"));
        ContainerFurnace container = new ContainerFurnace(player.inventory, furnace);
        observer.reset();
        container.slotClick(2, 0, 0, player);
        requireCount(player.inventory.getItemStack(), Items.diamond, 64, "Diamond partial pickup cursor");
        requireCount(furnace.getStackInSlot(2), Items.diamond, 2, "Diamond partial pickup output");
        require(
            observer.xp == 1 && observer.smelts == 1,
            "Partial pickup XP must reflect one extracted item: xp=" + observer.xp + ", smelts=" + observer.smelts);
        container.slotClick(2, 1, 0, player);
        require(observer.xp == 1 && observer.smelts == 1, "Full-cursor rejection repeated XP/callback");
        player.inventory.setInventorySlotContents(
            0,
            player.inventory.getItemStack()
                .splitStack(2));
        container.slotClick(2, 1, 0, player);
        requireCount(furnace.getStackInSlot(2), Items.diamond, 1, "Second partial diamond pickup");
        require(observer.xp == 2 && observer.smelts == 2, "Second extraction did not award exactly one XP");
        container.slotClick(2, 0, 0, player);
        require(furnace.getStackInSlot(2) == null, "Final diamond output was not cleared");
        require(observer.xp == 3 && observer.smelts == 3, "Final extraction XP/callback count is wrong");
        container.slotClick(2, 0, 0, player);
        require(observer.xp == 3 && observer.smelts == 3, "Empty output repeated XP/callback");
        require(count(player, furnace, Items.diamond) == 66, "Repeated diamond pickups did not conserve quantity");
    }

    private static void clear(EntityPlayerMP player) {
        player.inventory.setItemStack(null);
        for (int slot = 0; slot < player.inventory.getSizeInventory(); slot++) {
            player.inventory.setInventorySlotContents(slot, null);
        }
    }

    private static int count(EntityPlayerMP player, TileEntityFurnace furnace, Item item) {
        int total = checkedCount(player.inventory.getItemStack(), item);
        for (int slot = 0; slot < player.inventory.getSizeInventory(); slot++) {
            total += checkedCount(player.inventory.getStackInSlot(slot), item);
        }
        for (int slot = 0; slot < furnace.getSizeInventory(); slot++) {
            total += checkedCount(furnace.getStackInSlot(slot), item);
        }
        return total;
    }

    private static int checkedCount(ItemStack stack, Item item) {
        if (stack == null) return 0;
        require(stack.getItem() == item, "Unexpected item identity");
        require(stack.stackSize > 0 && stack.stackSize <= stack.getMaxStackSize(), "Empty or oversized stack");
        return stack.stackSize;
    }

    private static ItemStack tagged(Item item, int count, String marker) {
        ItemStack stack = new ItemStack(item, count);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("fixture", marker);
        stack.setTagCompound(tag);
        return stack;
    }

    private static void requireCount(ItemStack stack, Item item, int expected, String message) {
        if (expected == 0) {
            require(stack == null, message + ": expected no stack");
        } else {
            require(stack != null && stack.getItem() == item && stack.stackSize == expected, message);
        }
    }

    private static void requireEqual(ItemStack expected, ItemStack actual, String message) {
        require(actual != null && ItemStack.areItemStacksEqual(expected, actual), message);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    public static final class Observer {

        private final EntityPlayerMP player;
        private int smelts;
        private int xp;

        private Observer(EntityPlayerMP player) {
            this.player = player;
        }

        private void reset() {
            smelts = 0;
            xp = 0;
        }

        @SubscribeEvent
        public void smelt(PlayerEvent.ItemSmeltedEvent event) {
            if (event.player == player) smelts++;
        }

        @SubscribeEvent
        public void xp(EntityJoinWorldEvent event) {
            if (event.world == player.worldObj && event.entity instanceof EntityXPOrb
                && event.entity.posX == player.posX
                && event.entity.posZ == player.posZ + .5D
                && event.entity.posY == player.posY + .5D) {
                xp += ((EntityXPOrb) event.entity).getXpValue();
                event.setCanceled(true);
            }
        }
    }
}
