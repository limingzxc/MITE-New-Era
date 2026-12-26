package com.github.limingzxc.mitenewera.crafting.trial;

import static com.github.limingzxc.mitenewera.crafting.trial.TrialCraftingHostCheck.ticks;

import java.util.Arrays;
import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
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

/** D06-02. CRAFT-001/002, catalogue 784-786. The camp's provisional D0 of 50 gives 41 ticks at level zero. */
public final class TimedPlanksHostCheck implements HostRuleCheck {

    private static final int X = 12;
    private static final int Y = 249;
    private static final int Z = 12;

    @Override
    public String id() {
        return "D06-02-timed-planks";
    }

    @Override
    public void verify(HostTestContext context) {
        WorldServer world = (WorldServer) context.getWorld();
        require(world.getBlock(X, Y, Z) == Blocks.air, "Occupied plank test cell");
        EntityPlayerMP player = new EntityPlayerMP(
            MinecraftServer.getServer(),
            world,
            new GameProfile(UUID.randomUUID(), "MNEPlanks"),
            new ItemInWorldManager(world));
        new NetHandlerPlayServer(MinecraftServer.getServer(), new NetworkManager(false), player);
        player.theItemInWorldManager.setGameType(GameType.SURVIVAL);
        player.setPosition(X + 2.5, Y, Z + .5);
        PlayerState state = PlayerStateModule.getOrCreate(player);
        state.setFoodState(0, 6, 0, 0, 0, 0);
        require(state.getRawXp() == 0, "Expected level-zero fixture");
        try {
            TrialContainer hand = open(world, player, TrialCrafting.station());
            for (int wood = 1; wood <= 3; wood++) {
                hand.getSlot(5)
                    .putStack(new ItemStack(Blocks.log, 2, wood));
                expect(
                    hand.getSlot(0)
                        .getStack(),
                    Blocks.planks,
                    4,
                    wood);
                require(hand.benchTooLow() && hand.period() == 0, "Expected locked planks " + wood);
                hand.slotClick(0, 0, 0, player);
                ticks(player, 41);
                require(!hand.running(), "Hand station started " + wood);
                expect(
                    hand.getSlot(5)
                        .getStack(),
                    Blocks.log,
                    2,
                    wood);
                empty(player);
            }
            hand.getSlot(5)
                .putStack(null);
            player.closeContainer();
            TrialContainer table = open(world, player, Block.getBlockFromItem(TrialInventory.item("flint_bench")));
            for (int wood = 1; wood <= 3; wood++) {
                order(player, table, wood);
                Arrays.fill(player.inventory.mainInventory, null);
            }
            swap(player, table);
            capacity(player, table);
            require(state.getRawXp() == 0, "Normal planks changed XP");
            table.getSlot(5)
                .putStack(null);
            player.closeContainer();
        } finally {
            world.setBlockToAir(X, Y, Z);
        }
    }

    private static TrialContainer open(WorldServer world, EntityPlayerMP player, Block station) {
        require(world.setBlock(X, Y, Z, station), "Place plank test station");
        TrialContainer table = TrialCrafting.container(player, world, X, Y, Z);
        player.openContainer = table;
        require(table != null && table.canInteractWith(player), "Cannot use plank test station");
        return table;
    }

    private static void order(EntityPlayerMP player, TrialContainer table, int wood) {
        ItemStack tagged = new ItemStack(Blocks.log, 2, wood);
        tagged.setStackDisplayName("protected");
        table.getSlot(5)
            .putStack(tagged.copy());
        table.slotClick(0, 0, 0, player);
        ticks(player, 41);
        require(
            !table.running() && !table.getSlot(0)
                .getHasStack()
                && ItemStack.areItemStacksEqual(
                    tagged,
                    table.getSlot(5)
                        .getStack()),
            "Named log accepted " + wood);
        empty(player);

        table.getSlot(5)
            .putStack(new ItemStack(Blocks.log, 2, wood));
        expect(
            table.getSlot(0)
                .getStack(),
            Blocks.planks,
            4,
            wood);
        require(!table.benchTooLow() && table.period() == 41, "Wrong flint quote " + wood);
        table.slotClick(0, 0, 0, player);
        ticks(player, 40);
        require(table.running() && table.elapsed() == 40, "Wrong elapsed time " + wood);
        expect(
            table.getSlot(5)
                .getStack(),
            Blocks.log,
            2,
            wood);
        empty(player);
        ticks(player, 1);
        require(!table.running(), "Order did not finish " + wood);
        expect(
            table.getSlot(5)
                .getStack(),
            Blocks.log,
            1,
            wood);
        singleBatch(player, wood);
        ticks(player, 41);
        expect(
            table.getSlot(5)
                .getStack(),
            Blocks.log,
            1,
            wood);
        singleBatch(player, wood);
    }

    private static void swap(EntityPlayerMP player, TrialContainer table) {
        table.getSlot(5)
            .putStack(new ItemStack(Blocks.log, 2, 1));
        table.slotClick(0, 0, 0, player);
        ticks(player, 40);
        require(table.elapsed() == 40, "Missing spruce order");
        player.inventory.setItemStack(new ItemStack(Blocks.log, 2, 2));
        table.slotClick(5, 0, 0, player);
        ticks(player, 1);
        require(!table.running() && table.elapsed() == 0, "Birch inherited spruce progress");
        expect(
            table.getSlot(0)
                .getStack(),
            Blocks.planks,
            4,
            2);
        expect(
            table.getSlot(5)
                .getStack(),
            Blocks.log,
            2,
            2);
        expect(player.inventory.getItemStack(), Blocks.log, 2, 1);
        player.inventory.setItemStack(null);
        empty(player);
    }

    private static void capacity(EntityPlayerMP player, TrialContainer table) {
        ItemStack[] slots = player.inventory.mainInventory;
        for (int i = 0; i < slots.length; i++) slots[i] = new ItemStack(Blocks.stone, 64);
        table.getSlot(5)
            .putStack(new ItemStack(Blocks.log, 2, 3));
        slots[0] = new ItemStack(Blocks.planks, 60, 0);
        table.slotClick(0, 0, 0, player);
        require(!table.running(), "Oak stack offered space for jungle planks");
        expect(slots[0], Blocks.planks, 60, 0);
        expect(
            table.getSlot(5)
                .getStack(),
            Blocks.log,
            2,
            3);
        slots[1] = new ItemStack(Blocks.planks, 60, 3);
        table.slotClick(0, 0, 0, player);
        ticks(player, 40);
        require(table.elapsed() == 40, "Same-species merge rejected");
        slots[1].stackSize = 61;
        ticks(player, 1);
        require(!table.running(), "Order still running after loss of capacity");
        expect(slots[0], Blocks.planks, 60, 0);
        expect(slots[1], Blocks.planks, 61, 3);
        expect(
            table.getSlot(5)
                .getStack(),
            Blocks.log,
            2,
            3);
        slots[1].stackSize = 60;
        table.slotClick(0, 0, 0, player);
        ticks(player, 41);
        expect(slots[0], Blocks.planks, 60, 0);
        expect(slots[1], Blocks.planks, 64, 3);
        expect(
            table.getSlot(5)
                .getStack(),
            Blocks.log,
            1,
            3);
        for (int i = 2; i < slots.length; i++) expect(slots[i], Blocks.stone, 64, 0);
    }

    private static void singleBatch(EntityPlayerMP player, int wood) {
        int count = 0;
        for (ItemStack stack : player.inventory.mainInventory) {
            if (stack == null) continue;
            expect(stack, Blocks.planks, stack.stackSize, wood);
            count += stack.stackSize;
        }
        require(count == 4 && player.inventory.getItemStack() == null, "Expected one batch of planks " + wood);
    }

    private static void empty(EntityPlayerMP player) {
        require(player.inventory.getItemStack() == null, "Unexpected cursor stack");
        for (ItemStack stack : player.inventory.mainInventory) require(stack == null, "Unexpected stack " + stack);
    }

    private static void expect(ItemStack stack, Block block, int count, int wood) {
        ItemStack expected = new ItemStack(block, count, wood);
        require(ItemStack.areItemStacksEqual(expected, stack), "Expected " + expected + ", got " + stack);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
