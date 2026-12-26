package com.github.limingzxc.mitenewera.harvest;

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
import com.github.limingzxc.mitenewera.player.metabolism.FoodStatsBridge;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

/** C03-09. Inspect all four-bit states without ticking growth, support checks or melting. */
public final class LayeredHardnessHostCheck implements HostRuleCheck {

    private static final int X = 27, Y = 249, Z = 29;

    @Override
    public String id() {
        return "C03-09-layered-hardness";
    }

    @Override
    public void verify(HostTestContext context) {
        require(context.getWorld() instanceof WorldServer && FoodStatsBridge.isEnabled(), "Server bridge required");
        WorldServer world = (WorldServer) context.getWorld();
        require(world.isAirBlock(X, Y, Z) && world.isAirBlock(X, Y - 1, Z), "Layer fixture occupied");
        MinecraftServer server = MinecraftServer.getServer();
        EntityPlayerMP player = new EntityPlayerMP(
            server,
            world,
            new GameProfile(UUID.randomUUID(), "MNELayers"),
            new ItemInWorldManager(world));
        new NetHandlerPlayServer(server, new NetworkManager(false), player);
        player.theItemInWorldManager.setGameType(GameType.SURVIVAL);
        player.setPosition(X + 2.5, Y, Z + .5);
        player.onGround = true;
        PlayerState state = PlayerStateModule.getOrCreate(player);
        state.setFoodState(1, 1, 0, 0, 0, 0);
        try {
            require(world.setBlock(X, Y - 1, Z, Blocks.stone), "Missing support for snow");
            player.setCurrentItemOrArmor(0, new ItemStack(Items.iron_shovel));
            int[] depths = { 1, 2, 3, 4, 5, 6, 7, 8, 1, 2, 3, 4, 5, 6, 7, 8 };
            checkStates(world, player, Blocks.snow_layer, .1f, depths, 6f);
            require(Blocks.vine.getBlockHardness(world, X, Y, Z) == .2f, "Snow depth leaked into vines");
            player.setCurrentItemOrArmor(0, null);
            require(
                Blocks.snow_layer.getPlayerRelativeBlockHardness(player, world, X, Y, Z) == 0f,
                "Snow progressed without a shovel");
            int[] faces = { 1, 1, 1, 2, 1, 2, 2, 3, 1, 2, 2, 3, 2, 3, 3, 4 };
            checkStates(world, player, Blocks.vine, .2f, faces, 1f);
            require(Blocks.snow_layer.getBlockHardness(world, X, Y, Z) == .1f, "Vine faces leaked into snow");
            require(Blocks.snow.getBlockHardness(world, X, Y, Z) == .2f, "Solid snow hardness changed");
            require(state.getHunger() == 0f, "Read-only hardness queries charged the player");
            stackSnow(world, player, state);
        } finally {
            world.setBlockToAir(X, Y, Z);
            world.setBlockToAir(X, Y - 1, Z);
        }
    }

    private static void checkStates(WorldServer world, EntityPlayerMP player, Block block, float base, int[] multiples,
        float strength) {
        require(block.getBlockHardness(null, X, Y, Z) == base, "Missing world changed base hardness");
        int distant = 25000000;
        require(!world.blockExists(distant, Y, Z), "Expected an unloaded chunk");
        require(
            block.getBlockHardness(world, distant, Y, Z) == base && !world.blockExists(distant, Y, Z),
            "Hardness query loaded a chunk or changed the base");
        for (int meta = 0; meta < multiples.length; meta++) {
            String target = block.getUnlocalizedName() + " meta " + meta;
            require(world.setBlock(X, Y, Z, block, meta, 2), "Cannot set " + target);
            float expected = base * multiples[meta];
            require(block.getBlockHardness(world, X, Y, Z) == expected, "Wrong hardness for " + target);
            require(
                LayeredHardness.atPlacementMetadataZero(block, world, X, Y, Z) == base,
                "Placement inherited target metadata for " + target);
            float progress = block.getPlayerRelativeBlockHardness(player, world, X, Y, Z);
            require(Math.abs(progress - strength / (512f * expected)) < 1e-7f, "Wrong progress for " + target);
        }
    }

    private static void stackSnow(WorldServer world, EntityPlayerMP player, PlayerState state) {
        require(world.setBlock(X, Y, Z, Blocks.snow_layer, 3, 2), "Missing four-layer stack");
        ItemStack held = new ItemStack(Blocks.snow_layer, 2, 0);
        player.setCurrentItemOrArmor(0, held);
        ItemInWorldManager manager = player.theItemInWorldManager;
        require(manager.activateBlockOrUseItem(player, world, held, X, Y, Z, 1, .5f, 1f, .5f), "Stacking failed");
        require(
            world.getBlockMetadata(X, Y, Z) == 4 && Blocks.snow_layer.getBlockHardness(world, X, Y, Z) == .5f
                && held.stackSize == 1
                && state.getHunger() == .1f,
            "Stacking snow must consume one layer and charge only the base hardness");
        state.setFoodState(0, 0, .1f, 0, 0, 0);
        require(
            !manager.activateBlockOrUseItem(player, world, held, X, Y, Z, 1, .5f, 1f, .5f),
            "Exhausted player stacked snow");
        require(
            world.getBlock(X, Y, Z) == Blocks.snow_layer && world.getBlockMetadata(X, Y, Z) == 4
                && held.stackSize == 1
                && state.getHunger() == .1f,
            "Rejected placement changed the layer count, inventory or hunger");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
