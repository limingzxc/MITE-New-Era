package com.github.limingzxc.mitenewera.crafting.trial;

import static com.github.limingzxc.mitenewera.crafting.trial.TrialInventory.item;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings.GameType;

import com.github.limingzxc.mitenewera.item.damage.CopperPickaxeItem;
import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

/** Isolated player, actual grid clicks and repeated server advancement. Tick numbers are advanced by the fixture. */
public final class TrialCraftingHostCheck implements HostRuleCheck {

    private static final int X = 12;
    private static final int Y = 249;
    private static final int Z = 12;

    @Override
    public String id() {
        return "D06-01-trial-crafting";
    }

    @Override
    public void verify(HostTestContext context) {
        WorldServer world = (WorldServer) context.getWorld();
        require(world.getBlock(X, Y, Z) == Blocks.air, "Trial crafting needs a free test cell");
        EntityPlayerMP player = new EntityPlayerMP(
            MinecraftServer.getServer(),
            world,
            new GameProfile(UUID.randomUUID(), "MNETrialCraft"),
            new ItemInWorldManager(world));
        new NetHandlerPlayServer(MinecraftServer.getServer(), new NetworkManager(false), player);
        player.theItemInWorldManager.setGameType(GameType.SURVIVAL);
        player.setPosition(X + 2.5, Y, Z + .5);
        // Another fixture's removed entities can still be indexed until the next world tick.
        AxisAlignedBB area = player.boundingBox.expand(2, 2, 2);
        List<EntityItem> existing = world.getEntitiesWithinAABB(EntityItem.class, area);
        try {
            require(world.setBlock(X, Y, Z, TrialCrafting.station()), "Place hand station");
            chain(world, player);
            rejections(world, player);
            leftovers(world, player, area, existing);
        } finally {
            for (EntityItem drop : world.getEntitiesWithinAABB(EntityItem.class, area)) {
                if (!existing.contains(drop) && !drop.isDead) world.removeEntity(drop);
            }
            world.setBlockToAir(X, Y, Z);
        }
    }

    private static void chain(WorldServer world, EntityPlayerMP player) {
        ItemStack[] slots = player.inventory.mainInventory;
        slots[0] = new ItemStack(item("flint_fragment"), 3);
        slots[1] = new ItemStack(item("flint_fragment"));
        slots[2] = new ItemStack(item("leather"), 2);
        slots[3] = new ItemStack(item("stick"), 4);
        slots[4] = new ItemStack(item("log"), 2);
        slots[5] = new ItemStack(item("copper_ingot"), 4);
        PlayerState food = PlayerStateModule.getOrCreate(player);
        TrialContainer container = open(world, player);
        food.setFoodState(0, 0, 0, 0, 0, 0);
        arrange(player, "flint", 1);
        container.slotClick(0, 0, 0, player);
        ticks(player, 51);
        require(container.paused() && container.elapsed() == 0 && count(player, "flint") == 0, "No energy must pause");
        food.setFoodState(0, 6, 0, 0, 0, 0);
        ticks(player, 49);
        require(container.elapsed() == 49 && count(player, "flint") == 0, "No premature charge");
        ticks(player, 1);
        require(count(player, "flint_fragment") == 0 && count(player, "flint") == 1, "Split-stack flint");
        order(player, "sinew", 4, 50);
        ticks(player, 50);
        require(count(player, "sinew") == 4 && count(player, "leather") == 1, "One order only");
        order(player, "flint_knife", 1, 75);
        require(
            count(player, "sinew") == 3 && count(player, "stick") == 3 && count(player, "flint") == 0,
            "Knife ingredients");
        order(player, "flint_bench", 1, 100);
        require(count(player, "flint_knife") == 0 && count(player, "log") == 1, "Knife and log consumed");
        player.closeContainer();
        place(world, player, "flint_bench");
        open(world, player);
        order(player, "planks", 4, 41);
        require(count(player, "log") == 0, "Log consumed");
        order(player, "copper_bench", 1, 163);
        require(
            count(player, "leather") == 0 && count(player, "copper_ingot") == 3
                && count(player, "stick") == 2
                && count(player, "planks") == 3,
            "Copper upgrade costs");
        blockedPickaxe(player);
        player.closeContainer();
        place(world, player, "copper_bench");
        open(world, player);
        order(player, "copper_pickaxe", 1, 285);
        require(
            count(player, "copper_ingot") == 0 && count(player, "stick") == 0
                && item("copper_pickaxe") instanceof CopperPickaxeItem
                && food.getRawXp() == 0,
            "Normal pickaxe must consume exactly three ingots and two sticks");
        player.closeContainer();
    }

    private static void blockedPickaxe(EntityPlayerMP player) {
        TrialContainer table = (TrialContainer) player.openContainer;
        arrange(player, "copper_pickaxe", 1);
        require(table.benchTooLow() && table.period() == 0, "Flint bench must show a locked pickaxe");
        table.slotClick(0, 0, 0, player);
        table.slotClick(0, 0, 1, player);
        ticks(player, 285);
        require(
            !table.running() && table.getSlot(0)
                .getHasStack() && count(player, "copper_pickaxe") == 0 && player.inventory.getItemStack() == null,
            "Locked preview must not start or grant an output");
        for (int slot : new int[] { 1, 2, 3, 5, 8 }) table.slotClick(slot, 0, 1, player);
        require(
            count(player, "copper_ingot") == 3 && count(player, "stick") == 2 && !table.benchTooLow(),
            "Locked preview consumed materials or failed to clear");
    }

    private static TrialContainer open(WorldServer world, EntityPlayerMP player) {
        TrialContainer container = TrialCrafting.container(player, world, X, Y, Z);
        player.openContainer = container;
        require(container.canInteractWith(player), "Station did not admit fixture player");
        return container;
    }

    private static void order(EntityPlayerMP player, String result, int amount, int period) {
        TrialContainer container = (TrialContainer) player.openContainer;
        int before = count(player, result);
        arrange(player, result, amount);
        container.slotClick(0, 0, 0, player);
        ticks(player, period - 1);
        require(container.running() && count(player, result) == before, "Early output for " + result);
        ticks(player, 1);
        require(!container.running() && count(player, result) == before + amount, "Wrong output for " + result);
        for (int i = 1; i <= 9; i++) require(
            !container.getSlot(i)
                .getHasStack(),
            "Unconsumed input " + result);
    }

    /** Independent layouts for both the dedicated host check and the real integrated-player playthrough. */
    public static Item arrange(EntityPlayerMP player, String result, int amount) {
        switch (result) {
            case "flint":
                grid(player, "flint_fragment", "flint_fragment", null, "flint_fragment", "flint_fragment");
                break;
            case "sinew":
                grid(player, "leather");
                break;
            case "flint_knife":
                grid(player, "flint", "sinew", null, "stick");
                break;
            case "flint_bench":
                grid(player, "flint_knife", null, null, "log");
                break;
            case "planks":
                grid(player, "log");
                break;
            case "stick":
                grid(player, "planks", null, null, "planks");
                break;
            case "copper_bench":
                grid(player, "copper_ingot", "leather", null, "stick", "planks");
                break;
            case "copper_pickaxe":
                grid(player, "copper_ingot", "copper_ingot", "copper_ingot", null, "stick", null, null, "stick");
                break;
            default:
                throw new AssertionError("No test pattern for " + result);
        }
        ItemStack preview = player.openContainer.getSlot(0)
            .getStack();
        require(
            preview != null && preview.getItem() == item(result) && preview.stackSize == amount,
            "Incorrect preview for " + result);
        return item(result);
    }

    private static void grid(EntityPlayerMP player, String... cells) {
        TrialContainer container = (TrialContainer) player.openContainer;
        for (int i = 0; i < cells.length; i++) {
            if (cells[i] == null) continue;
            Item ingredient = item(cells[i]);
            int source = -1;
            for (int j = 0; j < player.inventory.mainInventory.length; j++) {
                ItemStack stack = player.inventory.getStackInSlot(j);
                if (stack != null && stack.getItem() == ingredient) {
                    source = container.getSlotFromInventory(player.inventory, j).slotNumber;
                    break;
                }
            }
            require(source >= 10 && player.inventory.getItemStack() == null, "Missing ingredient " + cells[i]);
            container.slotClick(source, 0, 0, player);
            container.slotClick(i + 1, 1, 0, player);
            if (player.inventory.getItemStack() != null) container.slotClick(source, 0, 0, player);
            ItemStack placed = container.getSlot(i + 1)
                .getStack();
            require(
                placed != null && placed.stackSize == 1
                    && placed.getItem() == ingredient
                    && player.inventory.getItemStack() == null,
                "Grid placement failed at " + (i + 1));
        }
    }

    private static void place(WorldServer world, EntityPlayerMP player, String id) {
        require(count(player, id) == 1, "Expected one " + id);
        for (int i = 0; i < player.inventory.mainInventory.length; i++) {
            ItemStack stack = player.inventory.mainInventory[i];
            if (stack == null || stack.getItem() != item(id)) continue;
            require(world.setBlock(X, Y, Z, Block.getBlockFromItem(stack.getItem())), "Place " + id);
            player.inventory.mainInventory[i] = null;
            return;
        }
        throw new AssertionError("No bench to place");
    }

    private static void rejections(WorldServer world, EntityPlayerMP player) {
        ItemStack[] slots = player.inventory.mainInventory;
        Arrays.fill(slots, null);
        slots[0] = new ItemStack(item("copper_ingot"), 3);
        slots[1] = new ItemStack(item("stick"), 2);
        TrialContainer table = open(world, player);
        arrange(player, "copper_pickaxe", 1);
        for (int mode = 0; mode <= 6; mode++) {
            table.slotClick(0, mode == 0 ? 1 : 0, mode, player);
            require(
                !table.running() && player.inventory.getItemStack() == null
                    && count(player, "copper_pickaxe") == 0
                    && table.getSlot(0)
                        .getHasStack(),
                "Preview bypass via mode " + mode);
        }
        ItemStack cursor = new ItemStack(Blocks.stone, 3);
        player.inventory.setItemStack(cursor);
        table.slotClick(0, 0, 0, player);
        require(table.running() && player.inventory.getItemStack() == cursor, "Held stack blocked start");
        table.slotClick(0, 0, 0, player);
        require(
            !table.running() && player.inventory.getItemStack() == cursor && cursor.stackSize == 3,
            "Held stack blocked cancellation or changed");
        player.inventory.setItemStack(null);

        table.slotClick(0, 0, 0, player);
        ticks(player, 284);
        table.slotClick(8, 0, 0, player);
        ticks(player, 1);
        require(
            !table.running() && count(player, "copper_pickaxe") == 0
                && player.inventory.getItemStack() != null
                && !table.getSlot(0)
                    .getHasStack(),
            "Final-tick ingredient removal");
        table.slotClick(8, 0, 0, player);
        table.slotClick(0, 0, 0, player);
        ticks(player, 10);
        require(table.elapsed() == 10, "A restarted order retained work");
        table.slotClick(0, 0, 0, player);
        ticks(player, 285);
        require(!table.running() && count(player, "copper_pickaxe") == 0, "Second left-click must cancel");
        table.slotClick(0, 0, 0, player);
        world.setBlock(X, Y, Z, TrialCrafting.station());
        ticks(player, 285);
        require(!table.running() && count(player, "copper_pickaxe") == 0, "Replaced station");
        for (int slot : new int[] { 1, 2, 3, 5, 8 }) {
            require(
                table.getSlot(slot)
                    .getHasStack(),
                "Cancellation consumed slot " + slot);
            table.getSlot(slot)
                .putStack(null);
        }
        player.closeContainer();

        table = open(world, player);
        for (int i = 0; i < slots.length; i++) slots[i] = new ItemStack(Blocks.stone, 64);
        ItemStack leather = new ItemStack(item("leather"), 2);
        table.getSlot(1)
            .putStack(leather);
        table.slotClick(0, 0, 0, player);
        ticks(player, 50);
        require(leather.stackSize == 2 && count(player, "sinew") == 0 && !table.running(), "No output room");
        slots[2] = null;
        table.slotClick(0, 0, 0, player);
        ticks(player, 49);
        slots[2] = new ItemStack(Blocks.stone, 64);
        ticks(player, 1);
        require(leather.stackSize == 2 && count(player, "sinew") == 0 && !table.running(), "Output slot filled");
        slots[2] = null;
        leather.setStackDisplayName("protected");
        table.getSlot(1)
            .putStack(leather);
        table.slotClick(0, 0, 0, player);
        ticks(player, 50);
        require(
            leather.stackSize == 2 && count(player, "sinew") == 0
                && !table.getSlot(0)
                    .getHasStack(),
            "Protect tagged inputs");
        table.getSlot(1)
            .putStack(null);
        player.closeContainer();
    }

    private static void leftovers(WorldServer world, EntityPlayerMP player, AxisAlignedBB area,
        List<EntityItem> existing) {
        Arrays.fill(player.inventory.mainInventory, null);
        TrialContainer table = open(world, player);
        int[] cells = { 5, 6, 8, 9 };
        for (int slot : cells) table.getSlot(slot)
            .putStack(new ItemStack(item("flint_fragment"), 2));
        ItemStack cursor = new ItemStack(item("flint"), 2);
        player.inventory.setItemStack(cursor);
        table.slotClick(0, 0, 0, player);
        ticks(player, 100);
        require(count(player, "flint") == 1 && !table.running(), "Translated pattern must complete only once");
        require(
            player.inventory.getItemStack() == cursor && cursor.stackSize == 2,
            "Matching output must enter the backpack without merging into the cursor");
        player.inventory.setItemStack(null);
        for (int slot : cells) {
            ItemStack rest = table.getSlot(slot)
                .getStack();
            require(rest != null && rest.stackSize == 1, "Need one fragment left per cell");
        }
        for (EntityItem drop : world.getEntitiesWithinAABB(EntityItem.class, area)) {
            require(existing.contains(drop), "Crafting produced a premature drop: " + drop.getEntityItem());
        }
        table.slotClick(0, 0, 0, player);
        ticks(player, 49);
        require(
            table.running() && !table.paused()
                && table.period() == 50
                && table.elapsed() == 49
                && ItemStack.areItemStacksEqual(
                    table.getSlot(0)
                        .getStack(),
                    new ItemStack(item("flint"))),
            "Need a running second order at 49/50 and a preview");
        for (int slot : cells) {
            require(
                ItemStack.areItemStacksEqual(
                    table.getSlot(slot)
                        .getStack(),
                    new ItemStack(item("flint_fragment"))),
                "Last tick consumed a fragment early");
        }
        player.closeContainer();
        require(
            player.openContainer == player.inventoryContainer && !table.canInteractWith(player),
            "Window still open");
        require(table.slotClick(0, 0, 0, player) == null, "Closed preview accepted a click");
        table.onContainerClosed(player);
        ticks(player, 2);
        table.advance(player);
        require(!table.running() && table.elapsed() == 0 && table.period() == 0, "Closed order retained progress");
        for (int slot = 0; slot <= 9; slot++) {
            require(
                !table.getSlot(slot)
                    .getHasStack(),
                "Closed order retained a preview or input");
        }
        int drops = 0;
        for (EntityItem drop : world.getEntitiesWithinAABB(EntityItem.class, area)) {
            if (existing.contains(drop)) continue;
            ItemStack stack = drop.getEntityItem();
            require(!drop.isDead && stack.getItem() == item("flint_fragment"), "Unexpected drop from closed grid");
            drops += stack.stackSize;
        }
        require(drops == 4 && count(player, "flint") == 1 && !table.running(), "Close must drop each input once");
    }

    public static void ticks(EntityPlayerMP player, int count) {
        for (int i = 0; i < count; i++) {
            player.ticksExisted++;
            TrialCrafting.advance(player);
            TrialCrafting.advance(player);
        }
    }

    private static int count(EntityPlayerMP player, String id) {
        Item expected = item(id);
        int count = 0;
        for (ItemStack stack : player.inventory.mainInventory) {
            if (stack != null && stack.getItem() == expected) count += stack.stackSize;
        }
        return count;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
