package com.github.limingzxc.mitenewera.crafting.trial;

import static com.github.limingzxc.mitenewera.crafting.trial.TrialCraftingHostCheck.ticks;

import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings.GameType;

import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

/** D06-03. CRAFT-005 / 787. The camp provisionally permits mixed planks and uses D0 = 50. */
public final class TimedSticksHostCheck implements HostRuleCheck {

    private static final int X = 12;
    private static final int Y = 249;
    private static final int Z = 12;

    @Override
    public String id() {
        return "D06-03-timed-sticks";
    }

    @Override
    public void verify(HostTestContext context) {
        WorldServer world = (WorldServer) context.getWorld();
        require(world.getBlock(X, Y, Z) == Blocks.air, "Occupied stick test cell");
        EntityPlayerMP player = new EntityPlayerMP(
            MinecraftServer.getServer(),
            world,
            new GameProfile(UUID.randomUUID(), "MNESticks"),
            new ItemInWorldManager(world));
        new NetHandlerPlayServer(MinecraftServer.getServer(), new NetworkManager(false), player);
        player.theItemInWorldManager.setGameType(GameType.SURVIVAL);
        player.setPosition(X + 2.5, Y, Z + .5);
        PlayerState state = PlayerStateModule.getOrCreate(player);
        state.setFoodState(0, 6, 0, 0, 0, 0);
        require(state.getRawXp() == 0, "Expected level-zero fixture");
        try {
            TrialContainer hand = open(player, world, TrialCrafting.station());
            reject(player, hand, 6, new ItemStack(Blocks.planks, 3, 1));
            ItemStack named = new ItemStack(Blocks.planks, 3, 1);
            named.setStackDisplayName("protected");
            reject(player, hand, 8, named);
            reject(player, hand, 8, new ItemStack(Blocks.planks, 3, 4));
            reject(player, hand, 8, new ItemStack(Blocks.planks, 3, 5));
            for (int upper = 0; upper < 4; upper++) {
                for (int lower = 0; lower < 4; lower++) {
                    order(player, hand, upper, lower, 50);
                }
            }
            player.closeContainer();
            for (String id : new String[] { "flint_bench", "copper_bench" }) {
                TrialContainer table = open(player, world, Block.getBlockFromItem(TrialInventory.item(id)));
                order(player, table, 3, 0, 41);
                player.closeContainer();
            }
            require(state.getRawXp() == 0, "Making sticks changed XP");
        } finally {
            world.setBlockToAir(X, Y, Z);
        }
    }

    private static TrialContainer open(EntityPlayerMP player, WorldServer world, Block station) {
        require(world.setBlock(X, Y, Z, station), "Place stick test station");
        TrialContainer table = TrialCrafting.container(player, world, X, Y, Z);
        require(table != null && table.canInteractWith(player), "Cannot use stick test station");
        player.openContainer = table;
        return table;
    }

    private static void reject(EntityPlayerMP player, TrialContainer table, int second, ItemStack other) {
        ItemStack first = new ItemStack(Blocks.planks, 2, 0);
        table.getSlot(5)
            .putStack(first.copy());
        require(
            !table.getSlot(0)
                .getHasStack(),
            "A stack filled two cells");
        table.getSlot(second)
            .putStack(other.copy());
        require(
            !table.getSlot(0)
                .getHasStack(),
            "Invalid stick preview for " + other);
        table.slotClick(0, 0, 0, player);
        ticks(player, 50);
        require(!table.running(), "Invalid stick recipe started");
        expect(table, 5, first);
        expect(table, second, other);
        sticks(player, 0);
        table.getSlot(5)
            .putStack(null);
        table.getSlot(second)
            .putStack(null);
    }

    private static void order(EntityPlayerMP player, TrialContainer table, int upper, int lower, int period) {
        int before = count(player);
        table.getSlot(5)
            .putStack(new ItemStack(Blocks.planks, 2, upper));
        table.getSlot(8)
            .putStack(new ItemStack(Blocks.planks, 3, lower));
        expect(table, 0, new ItemStack(Items.stick, 4));
        require(!table.benchTooLow() && table.period() == period, "Wrong stick quote at " + table.benchId());
        table.slotClick(0, 0, 0, player);
        ticks(player, period - 1);
        require(table.running() && table.elapsed() == period - 1, "Wrong stick progress");
        expect(table, 5, new ItemStack(Blocks.planks, 2, upper));
        expect(table, 8, new ItemStack(Blocks.planks, 3, lower));
        sticks(player, before);
        ticks(player, 1);
        require(!table.running(), "Stick order did not finish");
        sticks(player, before + 4);
        ticks(player, period);
        sticks(player, before + 4);
        expect(table, 5, new ItemStack(Blocks.planks, 1, upper));
        expect(table, 8, new ItemStack(Blocks.planks, 2, lower));
        table.getSlot(5)
            .putStack(null);
        table.getSlot(8)
            .putStack(null);
    }

    private static int count(EntityPlayerMP player) {
        int total = 0;
        for (ItemStack stack : player.inventory.mainInventory) {
            if (stack == null) continue;
            require(
                stack.stackSize > 0 && stack.stackSize <= stack.getMaxStackSize()
                    && ItemStack.areItemStacksEqual(stack, new ItemStack(Items.stick, stack.stackSize)),
                "Unexpected stack " + stack);
            total += stack.stackSize;
        }
        return total;
    }

    private static void sticks(EntityPlayerMP player, int expected) {
        require(
            player.inventory.getItemStack() == null && count(player) == expected,
            "Expected " + expected + " sticks");
    }

    private static void expect(TrialContainer table, int slot, ItemStack expected) {
        ItemStack actual = table.getSlot(slot)
            .getStack();
        require(ItemStack.areItemStacksEqual(actual, expected), "Expected " + expected + ", got " + actual);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
