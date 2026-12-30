package com.github.limingzxc.mitenewera.harvest;

import java.util.Collections;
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
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.entity.player.PlayerInteractEvent.Action;

import com.github.limingzxc.mitenewera.core.LaunchMode;
import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

/** Disposable dedicated-server assertions for the C03 host boundary. */
public final class HarvestHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "C03-02-harvest-host-adapter";
    }

    @Override
    public void verify(HostTestContext context) {
        if (!(context.getWorld() instanceof WorldServer)) throw new AssertionError("A real server world is required");
        WorldServer world = (WorldServer) context.getWorld();
        EntityPlayerMP player = createPlayer(world);
        PlayerState state = PlayerStateModule.getOrCreate(player);
        player.inventory.setInventorySlotContents(player.inventory.currentItem, new ItemStack(Items.wooden_pickaxe));
        state.setFoodState(1, 1, 0.0f, 0.0f, 0.0f, 0.0f);

        int x = 0;
        int y = 64;
        int z = 0;
        place(world, x, y, z, Blocks.stone);
        HarvestHostAdapter.TargetResolver targets = facts -> {
            return new HarvestRules.Target(
                facts.getBlockId(),
                facts.getMetadata(),
                facts.getBlockId()
                    .equals("block:minecraft:dirt") ? "material:soil" : "material:rock",
                facts.getHardness(),
                0,
                facts.isRequiresTool(),
                false,
                facts.isWeb(),
                facts.isAir());
        };
        HarvestHostAdapter.ToolResolver tools = (stack, target) -> {
            require(
                stack != null && stack.getItem() == Items.wooden_pickaxe,
                "Resolver must receive a copy of held item");
            return new HarvestRules.Tool(
                Collections.singleton("material:rock"),
                Collections.<String>emptySet(),
                0,
                false,
                4.0f,
                1.0f,
                1.0f,
                true);
        };

        HarvestHostAdapter.TargetResolver forgedMapping = facts -> new HarvestRules.Target(
            facts.getBlockId(),
            facts.getMetadata() + 1,
            facts.getBlockId()
                .equals("block:minecraft:dirt") ? "material:soil" : "material:rock",
            facts.getHardness(),
            0,
            facts.isRequiresTool(),
            false,
            facts.isWeb(),
            facts.isAir());
        expectIllegalArgument(
            () -> HarvestHostAdapter.open(world, player, x, y, z, forgedMapping, tools),
            "A resolver cannot forge the live metadata used for harvest admission");
        WorldServer otherWorld = MinecraftServer.getServer()
            .worldServerForDimension(-1);
        if (otherWorld != null && otherWorld != world) {
            expectIllegalArgument(
                () -> HarvestHostAdapter.open(otherWorld, player, x, y, z, targets, tools),
                "A player cannot start a mining session in a different server world");
        }

        HarvestHostAdapter.Session session = HarvestHostAdapter.open(world, player, x, y, z, targets, tools);
        require(
            session.preview()
                .isAllowed(),
            "Live stone and its metadata mapping must produce an allowed preview");
        HarvestRules.UpdatePlan first = session.update(true, true, false, 0, 2.0f);
        require(
            first.getProgress() > 0.0f && first.getHunger() == 0.01f && state.getHunger() == 0.02f,
            "Mining cost must pass through the shared global-rate path");
        HarvestRules.UpdatePlan duplicate = session.update(true, true, false, 0, 2.0f);
        require(
            duplicate.getProgress() == 0.0f && duplicate.getHunger() == 0.0f && state.getHunger() == 0.02f,
            "A duplicate request in the same world tick must not apply progress or charge twice");
        long previousTick = world.getTotalWorldTime();
        long previousDaylightTime = world.getWorldTime();
        world.setWorldTime(previousDaylightTime + 1L);
        require(
            world.getTotalWorldTime() == previousTick,
            "Changing daylight time must not advance the server tick used for mining deduplication");
        HarvestRules.UpdatePlan daylightOnly = session.update(true, true, false, 0, 2.0f);
        require(
            daylightOnly.getProgress() == 0.0f && daylightOnly.getHunger() == 0.0f && state.getHunger() == 0.02f,
            "A daylight-time change in the same server tick must not advance or charge mining again");
        world.setWorldTime(previousDaylightTime);
        world.getWorldInfo()
            .incrementTotalWorldTime(previousTick + 1L);
        require(world.getTotalWorldTime() == previousTick + 1L, "The fixture must advance total server time");
        HarvestRules.UpdatePlan nextTick = session.update(true, true, false, 0, 2.0f);
        require(
            nextTick.getProgress() > 0.0f && nextTick.getHunger() == 0.01f && state.getHunger() == 0.04f,
            "A valid mining update on the next world tick must advance and charge once again");
        HarvestRules.CompletionPlan complete = session.complete(true);
        require(complete.getStatus() == HarvestRules.CompletionStatus.READY, "Current target may complete");
        require(
            session.complete(true)
                .getStatus() == HarvestRules.CompletionStatus.ALREADY_COMMITTED,
            "A completion damage request may be committed only once");

        place(world, x, y, z, Blocks.stone);
        HarvestHostAdapter.Session staleSession = HarvestHostAdapter.open(world, player, x, y, z, targets, tools);
        place(world, x, y, z, Blocks.dirt);
        require(
            staleSession.complete(true)
                .getStatus() == HarvestRules.CompletionStatus.STALE_STATE,
            "Changing block identity after opening must reject completion");

        place(world, x, y, z, Blocks.stone);
        state.setFoodState(1, 1, 0.0f, 0.0f, 0.0f, 0.0f);
        player.capabilities.disableDamage = true;
        HarvestHostAdapter.Session damageExempt = HarvestHostAdapter.open(world, player, x, y, z, targets, tools);
        damageExempt.update(true, true, false, 0, 1.0f);
        require(state.getHunger() == 0.0f, "Disable-damage exemption must use the shared cost path");
        player.capabilities.disableDamage = false;

        state.setFoodState(1, 1, 0.0f, 0.0f, 0.0f, 0.0f);
        player.capabilities.isCreativeMode = true;
        HarvestHostAdapter.Session creative = HarvestHostAdapter.open(world, player, x, y, z, targets, tools);
        HarvestRules.UpdatePlan creativeUpdate = creative.update(true, true, false, 0, 1.0f);
        require(
            creativeUpdate.getHunger() == 0.0f && state.getHunger() == 0.0f,
            "Creative mode must not charge a mining update");
        player.capabilities.isCreativeMode = false;
        checkSurvivalMining(world, player, state, x, y, z);
    }

    private static void checkSurvivalMining(WorldServer world, EntityPlayerMP player, PlayerState state, int x, int y,
        int z) {
        new NetHandlerPlayServer(MinecraftServer.getServer(), new NetworkManager(false), player);
        ItemInWorldManager manager = player.theItemInWorldManager;
        manager.setGameType(GameType.SURVIVAL);
        player.setPosition(x + 1.5, y + 2, z + .5);
        player.onGround = true;
        player.setCurrentItemOrArmor(0, null);
        place(world, x, y, z, Blocks.gravel);
        float gravel = Blocks.gravel.getPlayerRelativeBlockHardness(player, world, x, y, z);
        float expected = 1f / (512f * Blocks.gravel.getBlockHardness(world, x, y, z));
        place(world, x, y, z, Blocks.log);
        float wood = Blocks.log.getPlayerRelativeBlockHardness(player, world, x, y, z);
        boolean removed = manager.tryHarvestBlock(x, y, z);
        require(
            Math.abs(gravel - expected) < .000001f && wood == 0 && !removed && world.getBlock(x, y, z) == Blocks.log,
            "Bare hand gravel progress " + gravel
                + " expected "
                + expected
                + ", wood "
                + wood
                + ", removed "
                + removed);
        if (LaunchMode.survival()) {
            // The live survival manager owns START, including the rejection hint, after Forge's event.
            manager.onBlockClicked(x, y, z, 1);
            manager.uncheckedTryHarvestBlock(x, y, z);
            require(world.getBlock(x, y, z) == Blocks.log, "Bare hand must not take a log");
            world.setBlockToAir(x, y, z);
            return;
        }
        require(
            ForgeEventFactory.onPlayerInteract(player, Action.LEFT_CLICK_BLOCK, x, y, z, 1, world)
                .isCanceled(),
            "An empty hand must not start a log dig");
        for (Block block : new Block[] { Blocks.log2, Blocks.planks, Blocks.stone, Blocks.cobblestone,
            Blocks.sandstone }) {
            place(world, x, y, z, block);
            require(
                block.getPlayerRelativeBlockHardness(player, world, x, y, z) == 0 && !manager.tryHarvestBlock(x, y, z),
                "Missing required tool for " + block);
        }
        for (Block block : new Block[] { Blocks.sand, Blocks.grass, Blocks.dirt, Blocks.clay, Blocks.gravel }) {
            place(world, x, y, z, block);
            float progress = block.getPlayerRelativeBlockHardness(player, world, x, y, z);
            require(
                Math.abs(progress - 1f / (512f * block.getBlockHardness(world, x, y, z))) < .000001f,
                "Incorrect hand progress for " + block);
        }
        player.setCurrentItemOrArmor(0, new ItemStack(Items.iron_shovel));
        require(
            Math.abs(Blocks.gravel.getPlayerRelativeBlockHardness(player, world, x, y, z) - expected * 6f) < .000001f,
            "Shovel efficiency must apply exactly once");
        place(world, x, y, z, Blocks.log);
        player.setCurrentItemOrArmor(0, new ItemStack(Items.iron_pickaxe));
        require(
            Blocks.log.getPlayerRelativeBlockHardness(player, world, x, y, z) == 0 && !manager.tryHarvestBlock(x, y, z),
            "Wrong tool must not remove a log");
        player.setCurrentItemOrArmor(0, new ItemStack(Items.iron_axe));
        require(
            !ForgeEventFactory.onPlayerInteract(player, Action.LEFT_CLICK_BLOCK, x, y, z, 1, world)
                .isCanceled() && Blocks.log.getPlayerRelativeBlockHardness(player, world, x, y, z) > 0,
            "Axe must start and advance");
        state.setFoodState(0, 0, 0f, 0f, 0f, 0f);
        require(
            Blocks.log.getPlayerRelativeBlockHardness(player, world, x, y, z) == 0 && !manager.tryHarvestBlock(x, y, z),
            "No energy must reject a positive-hardness action even with an axe");
        player.setCurrentItemOrArmor(0, null);
        manager.setGameType(GameType.CREATIVE);
        require(manager.tryHarvestBlock(x, y, z), "Creative mode must retain instant removal");
        place(world, x, y, z, Blocks.stone);
    }

    private static void place(WorldServer world, int x, int y, int z, Block block) {
        world.setBlock(x, y, z, block, 0, 3);
        require(
            world.getBlock(x, y, z) == block && world.getBlockMetadata(x, y, z) == 0,
            "Could not establish fixture block and metadata");
    }

    private static EntityPlayerMP createPlayer(WorldServer world) {
        return new EntityPlayerMP(
            MinecraftServer.getServer(),
            world,
            new GameProfile(UUID.randomUUID(), "MNEHarvestFixture"),
            new ItemInWorldManager(world));
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void expectIllegalArgument(Runnable action, String message) {
        try {
            action.run();
            throw new AssertionError(message);
        } catch (IllegalArgumentException expected) {
            // Expected fail-closed resolver validation.
        }
    }
}
