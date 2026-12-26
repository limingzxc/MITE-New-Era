package com.github.limingzxc.mitenewera.crafting.trial;

import static com.github.limingzxc.mitenewera.crafting.trial.TrialCraftingHostCheck.ticks;

import java.util.Arrays;
import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings.GameType;

import com.github.limingzxc.mitenewera.MiteNewEra;
import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.progression.ProgressionRules;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

import cpw.mods.fml.common.registry.GameRegistry;

/** G01-02. Independent catalogue layouts through real station previews, timed clicks and backpack settlement. */
public final class MaterialCraftingHostCheck implements HostRuleCheck {

    private static final int X = 12, Y = 249, Z = 12;

    @Override
    public String id() {
        return "G01-02-material-crafting";
    }

    @Override
    public void verify(HostTestContext context) {
        WorldServer world = (WorldServer) context.getWorld();
        require(world.getBlock(X, Y, Z) == Blocks.air, "Occupied material test cell");
        EntityPlayerMP player = new EntityPlayerMP(
            MinecraftServer.getServer(),
            world,
            new GameProfile(UUID.randomUUID(), "MNEMaterials"),
            new ItemInWorldManager(world));
        new NetHandlerPlayServer(MinecraftServer.getServer(), new NetworkManager(false), player);
        player.theItemInWorldManager.setGameType(GameType.SURVIVAL);
        player.setPosition(X + 2.5, Y, Z + .5);
        PlayerState state = PlayerStateModule.getOrCreate(player);
        state.setFoodState(0, 6, 0, 0, 0, 0);
        int xp = ProgressionRules.xpRequiredForLevel(200);
        state.changeExperience(xp, false, player.getHealth());
        try {
            open(world, player, "trial_station");
            shards(player, Items.emerald, "emerald_shard");
            shards(player, Items.diamond, "diamond_shard");
            shards(player, Items.quartz, "quartz_shard");
            shards(player, Item.getItemFromBlock(Blocks.glass_pane), "glass_shard");
            shards(player, Item.getItemFromBlock(Blocks.obsidian), "obsidian_fragment");
            Item flake = registered("flint_fragment");
            order(player, flake, 4, Items.flint);
            order(player, Items.flint, 1, flake, flake, null, flake, flake);
            capacity(player);
            metal(world, player, "copper", "flint");
            metal(world, player, "silver", "flint");
            metal(world, player, "gold", "flint");
            metal(world, player, "iron", "copper");
            metal(world, player, "ancient_metal", "iron");
            metal(world, player, "mithril", "ancient_metal");
            metal(world, player, "adamantium", "mithril");
            require(state.getRawXp() == xp, "Material orders changed XP");
            player.closeContainer();
        } finally {
            world.setBlockToAir(X, Y, Z);
        }
    }

    private static Item registered(String id) {
        Item item = GameRegistry.findItem(MiteNewEra.MODID, id);
        require(item != null, "Missing material or bench " + id);
        return item;
    }

    private static TrialContainer open(WorldServer world, EntityPlayerMP player, String id) {
        if (player.openContainer instanceof TrialContainer) player.closeContainer();
        Block block = GameRegistry.findBlock(MiteNewEra.MODID, id);
        require(block != null && (world.getBlock(X, Y, Z) == block || world.setBlock(X, Y, Z, block)), "Place " + id);
        TrialContainer table = TrialCrafting.container(player, world, X, Y, Z);
        require(table != null && table.canInteractWith(player) && id.equals(table.benchId()), "Open " + id);
        player.openContainer = table;
        return table;
    }

    private static void shards(EntityPlayerMP player, Item whole, String name) {
        Item shard = registered(name);
        order(player, whole, 1, square(shard));
        order(player, shard, 9, null, null, null, null, whole);
    }

    private static Item[] square(Item material) {
        Item[] cells = new Item[9];
        Arrays.fill(cells, material);
        return cells;
    }

    private static void metal(WorldServer world, EntityPlayerMP player, String name, String previous) {
        boolean gold = name.equals("gold"), iron = name.equals("iron");
        Item ingot = gold ? Items.gold_ingot : iron ? Items.iron_ingot : registered(name + "_ingot");
        Item block = gold || iron ? Item.getItemFromBlock(gold ? Blocks.gold_block : Blocks.iron_block)
            : registered(name + "_block");
        Item nugget = gold ? Items.gold_nugget : registered(name + "_nugget");
        Item chain = registered(name + "_chain");
        require(ingot.getItemStackLimit() == 8, "Wrong ingot stack limit " + name);
        TrialContainer hand = open(world, player, "trial_station");
        order(player, ingot, 1, square(nugget));
        order(player, ingot, 9, block);
        hand.getSlot(5)
            .putStack(new ItemStack(ingot));
        expect(
            hand.getSlot(0)
                .getStack(),
            nugget,
            9);
        hand.slotClick(0, 0, 0, player);
        require(hand.benchTooLow() && hand.period() == 0 && !hand.running(), "Unlocked " + name + " nuggets");
        expect(
            hand.getSlot(5)
                .getStack(),
            ingot,
            1);
        empty(player);
        hand.getSlot(5)
            .putStack(null);

        open(world, player, previous + "_bench");
        order(
            player,
            registered(name + "_bench"),
            1,
            ingot,
            Items.leather,
            null,
            Items.stick,
            Item.getItemFromBlock(Blocks.planks));
        open(world, player, name + "_bench");
        order(player, nugget, 9, ingot);
        order(player, block, 1, square(ingot));
        order(player, chain, 1, null, nugget, null, nugget, null, nugget, null, nugget, null);
        order(player, nugget, 4, chain);
    }

    /** Two units per occupied cell leave a second batch ready. No second click means no second charge. */
    private static void order(EntityPlayerMP player, Item result, int count, Item... inputs) {
        TrialContainer table = (TrialContainer) player.openContainer;
        for (int i = 0; i < inputs.length; i++) {
            if (inputs[i] != null) table.getSlot(i + 1)
                .putStack(new ItemStack(inputs[i], 2));
        }
        expect(
            table.getSlot(0)
                .getStack(),
            result,
            count);
        int period = table.period();
        require(period >= 25 && !table.benchTooLow(), "Blocked " + result + " at " + table.benchId());
        table.slotClick(0, 0, 0, player);
        ticks(player, period - 1);
        require(table.running() && table.elapsed() == period - 1, "Early completion of " + result);
        checkGrid(table, inputs, 2);
        empty(player);
        ticks(player, 1);
        require(!table.running(), "Order still running for " + result);
        ticks(player, 1);
        checkGrid(table, inputs, 1);
        ItemStack[] slots = player.inventory.mainInventory;
        if (count == 9 && result.getItemStackLimit() == 8) {
            expect(slots[0], result, 8);
            expect(slots[1], result, 1);
            slots[1] = null;
        } else {
            expect(slots[0], result, count);
        }
        slots[0] = null;
        empty(player);
        for (int i = 1; i <= 9; i++) table.getSlot(i)
            .putStack(null);
    }

    private static void checkGrid(TrialContainer table, Item[] inputs, int count) {
        for (int i = 0; i < 9; i++) {
            ItemStack actual = table.getSlot(i + 1)
                .getStack();
            if (i < inputs.length && inputs[i] != null) expect(actual, inputs[i], count);
            else require(actual == null, "Unexpected stack in grid cell " + i);
        }
    }

    private static void capacity(EntityPlayerMP player) {
        TrialContainer table = (TrialContainer) player.openContainer;
        Item block = Item.getItemFromBlock(Blocks.gold_block);
        ItemStack named = new ItemStack(block);
        named.setStackDisplayName("protected");
        for (ItemStack invalid : new ItemStack[] { named, new ItemStack(block, 5), new ItemStack(block, 1, 1),
            new ItemStack(Items.gold_nugget, 9) }) {
            table.getSlot(5)
                .putStack(invalid.copy());
            table.slotClick(0, 0, 0, player);
            require(
                !table.running() && !table.getSlot(0)
                    .getHasStack()
                    && ItemStack.areItemStacksEqual(
                        invalid,
                        table.getSlot(5)
                            .getStack()),
                "Accepted " + invalid);
            empty(player);
        }
        table.getSlot(5)
            .putStack(new ItemStack(block));
        expect(
            table.getSlot(0)
                .getStack(),
            Items.gold_ingot,
            9);
        int period = table.period();
        table.slotClick(0, 0, 0, player);
        ticks(player, period - 1);
        require(table.running() && table.elapsed() == period - 1, "Missing cancellable order");
        table.slotClick(0, 0, 0, player);
        ticks(player, 1);
        require(!table.running() && table.elapsed() == 0, "Cancellation did not clear progress");
        expect(
            table.getSlot(5)
                .getStack(),
            block,
            1);
        empty(player);

        ItemStack[] slots = player.inventory.mainInventory;
        for (int i = 0; i < slots.length; i++) slots[i] = new ItemStack(Blocks.stone, 64);
        table.slotClick(0, 0, 0, player);
        require(!table.running(), "Full backpack started an order");
        expect(
            table.getSlot(5)
                .getStack(),
            block,
            1);
        expect(slots[0], Item.getItemFromBlock(Blocks.stone), 64);
        slots[0] = null;
        table.slotClick(0, 0, 0, player);
        require(!table.running() && slots[0] == null, "One slot accepted nine ingots");
        expect(
            table.getSlot(5)
                .getStack(),
            block,
            1);
        slots[1] = new ItemStack(Items.gold_ingot, 7);
        table.slotClick(0, 0, 0, player);
        ticks(player, period - 1);
        require(table.elapsed() == period - 1, "Exact capacity rejected");
        expect(slots[1], Items.gold_ingot, 7);
        slots[1].stackSize = 8;
        ticks(player, 1);
        require(!table.running() && slots[0] == null, "Partial settlement after last-tick capacity loss");
        expect(
            table.getSlot(5)
                .getStack(),
            block,
            1);
        expect(slots[1], Items.gold_ingot, 8);
        slots[1].stackSize = 7;
        table.slotClick(0, 0, 0, player);
        ticks(player, period);
        require(
            !table.running() && !table.getSlot(5)
                .getHasStack(),
            "Retry failed to consume gold block");
        expect(slots[0], Items.gold_ingot, 8);
        expect(slots[1], Items.gold_ingot, 8);
        for (int i = 2; i < slots.length; i++) expect(slots[i], Item.getItemFromBlock(Blocks.stone), 64);
        Arrays.fill(slots, null);
        empty(player);
    }

    private static void empty(EntityPlayerMP player) {
        require(player.inventory.getItemStack() == null, "Unexpected cursor stack");
        for (ItemStack stack : player.inventory.mainInventory) {
            if (stack != null) throw new AssertionError("Unexpected material output " + stack);
        }
    }

    private static void expect(ItemStack actual, Item item, int count) {
        ItemStack expected = new ItemStack(item, count);
        require(ItemStack.areItemStacksEqual(expected, actual), "Expected " + expected + ", got " + actual);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
