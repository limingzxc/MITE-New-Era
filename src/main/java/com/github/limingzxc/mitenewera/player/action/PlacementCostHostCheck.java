package com.github.limingzxc.mitenewera.player.action;

import java.util.UUID;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.BlockEvent;

import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.metabolism.FoodStatsBridge;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/** B06-05, exercise the real Forge server placement hook and its final result. */
public final class PlacementCostHostCheck implements HostRuleCheck {

    private static final int X = 37;
    private static final int Y = 249;
    private static final int Z = 37;

    @Override
    public String id() {
        return "B06-05-placement-costs";
    }

    @Override
    public void verify(HostTestContext context) {
        require(context.getWorld() instanceof WorldServer, "Placement checks require a real server world");
        require(FoodStatsBridge.isEnabled(), "Enable the FoodStats bridge to run placement checks");
        WorldServer world = (WorldServer) context.getWorld();
        require(world.provider.dimensionId == 0, "Placement fixture requires the Overworld");
        require(world.isAirBlock(X, Y, Z) && world.isAirBlock(X, Y, Z + 1), "Placement cells must be empty");
        require(world.setBlock(X, Y - 1, Z, Blocks.stone, 0, 3), "Placement support was not created");
        require(world.setBlock(X, Y - 1, Z + 1, Blocks.stone, 0, 3), "Second placement support was not created");

        SamplePlayer player = new SamplePlayer(world);
        PlayerState state = PlayerStateModule.getOrCreate(player);
        CancelPlacement cancel = new CancelPlacement(player);
        MinecraftForge.EVENT_BUS.register(cancel);
        try {
            player.setPosition(X + .5D, Y, Z + 2.5D);
            state.setFoodState(5, 4, 0.0f, 1.25f, 0.25f, 0.125f);
            Item stone = Item.getItemFromBlock(Blocks.stone);
            ItemStack stack = new ItemStack(stone, 2, 0);

            require(place(player, world, stack, Z), "Successful stone placement was rejected");
            require(
                stack.stackSize == 1 && world.getBlock(X, Y, Z) == Blocks.stone,
                "Successful placement did not consume exactly one block");
            require(state.getHunger() == 1.5f, "Successful placement charged the wrong hardness cost");

            require(place(player, world, stack, Z + 1), "Second stone placement was rejected");
            require(stack.stackSize == 0 && state.getHunger() == 3.0f, "Two placements must charge exactly once each");

            world.setBlockToAir(X, Y, Z);
            state.setFoodState(5, 4, 0.0f, 1.25f, 0.25f, 0.125f);
            stack = new ItemStack(stone, 1, 0);
            cancel.enabled = true;
            require(!place(player, world, stack, Z), "Cancelled placement unexpectedly succeeded");
            require(
                stack.stackSize == 1 && world.isAirBlock(X, Y, Z) && state.getHunger() == 0.0f,
                "Cancelled placement changed the block, stack, or hunger");
            cancel.enabled = false;

            state.setFoodState(0, 0, 0.0f, 1.25f, 0.25f, 0.125f);
            stack = new ItemStack(stone, 1, 0);
            require(!place(player, world, stack, Z), "Zero-energy positive-hardness placement was allowed");
            require(
                stack.stackSize == 1 && world.isAirBlock(X, Y, Z) && state.getHunger() == 0.0f,
                "Zero-energy rejection was not side-effect free");

            stack = new ItemStack(Item.getItemFromBlock(Blocks.torch), 1, 0);
            require(place(player, world, stack, Z), "Zero-hardness torch placement was rejected");
            require(
                stack.stackSize == 0 && world.getBlock(X, Y, Z) == Blocks.torch && state.getHunger() == 0.0f,
                "Zero-hardness placement must be allowed without a hunger charge");
            world.setBlockToAir(X, Y, Z);

            player.theItemInWorldManager.setGameType(WorldSettings.GameType.CREATIVE);
            stack = new ItemStack(stone, 1, 0);
            require(place(player, world, stack, Z), "Creative placement was rejected");
            require(stack.stackSize == 1 && state.getHunger() == 0.0f, "Creative placement must not consume or charge");
            world.setBlockToAir(X, Y, Z);
            player.theItemInWorldManager.setGameType(WorldSettings.GameType.SURVIVAL);

            state.setFoodState(5, 4, 0.0f, 1.25f, 0.25f, 0.125f);
            player.capabilities.disableDamage = true;
            stack = new ItemStack(stone, 1, 0);
            require(place(player, world, stack, Z), "Damage-exempt placement was rejected");
            require(
                stack.stackSize == 0 && state.getHunger() == 0.0f,
                "Damage-exempt placement must not charge hunger");
            player.capabilities.disableDamage = false;
        } finally {
            MinecraftForge.EVENT_BUS.unregister(cancel);
            world.setBlockToAir(X, Y, Z);
            world.setBlockToAir(X, Y, Z + 1);
            world.setBlockToAir(X, Y - 1, Z);
            world.setBlockToAir(X, Y - 1, Z + 1);
        }
    }

    private static boolean place(SamplePlayer player, WorldServer world, ItemStack stack, int z) {
        player.inventory.currentItem = 0;
        player.inventory.setInventorySlotContents(0, stack);
        return player.theItemInWorldManager.activateBlockOrUseItem(player, world, stack, X, Y - 1, z, 1, .5f, 1f, .5f);
    }

    public static final class CancelPlacement {

        private final EntityPlayerMP player;
        private boolean enabled;

        private CancelPlacement(EntityPlayerMP player) {
            this.player = player;
        }

        @SubscribeEvent
        public void cancel(BlockEvent.PlaceEvent event) {
            if (enabled && event.player == player) event.setCanceled(true);
        }
    }

    private static final class SamplePlayer extends EntityPlayerMP {

        private SamplePlayer(WorldServer world) {
            super(
                MinecraftServer.getServer(),
                world,
                new GameProfile(UUID.randomUUID(), "MNEPlacementCost"),
                new ItemInWorldManager(world));
        }

        @Override
        public void onUpdateEntity() {}

        @Override
        public void sendPlayerAbilities() {
            // The probe has no network connection. The manager still updates the real capabilities.
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
