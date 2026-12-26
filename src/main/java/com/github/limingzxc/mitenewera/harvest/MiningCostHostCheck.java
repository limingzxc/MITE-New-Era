package com.github.limingzxc.mitenewera.harvest;

import java.util.UUID;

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
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent.BreakSpeed;
import net.minecraftforge.event.world.BlockEvent.BreakEvent;

import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.metabolism.FoodStatsBridge;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/** C03-03. Real Forge manager paths with a controlled total-time clock and no metabolism ticks. */
public final class MiningCostHostCheck implements HostRuleCheck {

    private static final int X = 23, Y = 249, Z = 24;

    @Override
    public String id() {
        return "C03-03-mining-costs";
    }

    @Override
    public void verify(HostTestContext context) {
        require(context.getWorld() instanceof WorldServer && FoodStatsBridge.isEnabled(), "Server bridge required");
        WorldServer world = (WorldServer) context.getWorld();
        require(world.isAirBlock(X, Y, Z) && world.isAirBlock(X, Y - 1, Z), "Mining area occupied");
        MinecraftServer server = MinecraftServer.getServer();
        EntityPlayerMP player = new EntityPlayerMP(
            server,
            world,
            new GameProfile(UUID.randomUUID(), "MNEMiningCost"),
            new ItemInWorldManager(world));
        new NetHandlerPlayServer(server, new NetworkManager(false), player);
        ItemInWorldManager manager = player.theItemInWorldManager;
        manager.setGameType(GameType.SURVIVAL);
        player.setPosition(X + 2.5, Y, Z + .5);
        player.onGround = true;
        PlayerState state = PlayerStateModule.getOrCreate(player);
        state.setFoodState(1, 1, 0, .25f, .125f, .5f);
        long start = world.getTotalWorldTime();
        String drops = world.getGameRules()
            .getGameRuleStringValue("doTileDrops");
        Conditions conditions = new Conditions(player);
        MinecraftForge.EVENT_BUS.register(conditions);
        try {
            world.getGameRules()
                .setOrCreateGameRule("doTileDrops", "false");
            require(world.setBlock(X, Y - 1, Z, Blocks.stone), "Support placement failed");
            require(world.setBlock(X, Y, Z, Blocks.gravel), "Gravel placement failed");
            manager.onBlockClicked(X, Y, Z, 1);
            require(state.getHunger() == 0f, "Initial non-instant click charged");
            for (int i = 1; i <= 100; i++) {
                float before = state.getHunger();
                next(world);
                float query = Blocks.gravel.getPlayerRelativeBlockHardness(player, world, X, Y, Z);
                require(query > 0 && state.getHunger() == before, "Read-only preview charged");
                manager.updateBlockRemoving();
                require(state.getHunger() == before + .01f, "Missing valid update " + i);
                manager.updateBlockRemoving();
                require(state.getHunger() == before + .01f, "Charged twice within one world tick");
            }
            float paid = state.getHunger();
            require(
                Math.abs(paid - 1f) < .00001f && state.getNutritionOnlyHunger() == .25f
                    && state.getHealProgress() == .125f
                    && state.getStarveProgress() == .5f,
                "Wrong 100-update total");
            manager.cancelDestroyingBlock(X, Y, Z);
            update(world, manager);
            require(state.getHunger() == paid, "Cancellation charged");
            manager.onBlockClicked(X, Y, Z, 1);
            player.setPosition(X + 12.5, Y, Z + .5);
            update(world, manager);
            player.setPosition(X + 2.5, Y, Z + .5);
            update(world, manager);
            require(state.getHunger() == paid, "Out-of-reach dig resumed");
            manager.cancelDestroyingBlock(X, Y, Z);

            // At level zero the initial sample plus 307 updates first reaches 1/(512 * .6) * 308 >= 1.
            state.setFoodState(1, 1, 0, 0, 0, 0);
            manager.onBlockClicked(X, Y, Z, 1);
            manager.uncheckedTryHarvestBlock(X, Y, Z);
            for (int i = 1; i <= 306; i++) update(world, manager);
            require(
                world.getBlock(X, Y, Z) == Blocks.gravel && Math.abs(state.getHunger() - 3.06f) < .00001f,
                "Bare-hand gravel finished early");
            update(world, manager);
            require(
                world.isAirBlock(X, Y, Z) && Math.abs(state.getHunger() - 3.07f) < .00001f,
                "Bare-hand gravel did not finish on sample 308");
            paid = state.getHunger();
            require(world.setBlock(X, Y, Z, Blocks.gravel), "Second gravel placement failed");
            ItemStack shovel = new ItemStack(Items.iron_shovel);
            player.setCurrentItemOrArmor(0, shovel);
            manager.onBlockClicked(X, Y, Z, 1);
            player.setCurrentItemOrArmor(0, shovel.copy());
            update(world, manager);
            player.setCurrentItemOrArmor(0, shovel);
            update(world, manager);
            require(state.getHunger() == paid, "Replacement or stale tool charged");
            manager.cancelDestroyingBlock(X, Y, Z);
            manager.onBlockClicked(X, Y, Z, 1);
            world.setBlockMetadataWithNotify(X, Y, Z, 2, 3);
            update(world, manager);
            world.setBlockMetadataWithNotify(X, Y, Z, 0, 3);
            update(world, manager);
            require(state.getHunger() == paid, "Stale metadata charged");
            manager.cancelDestroyingBlock(X, Y, Z);
            manager.onBlockClicked(X, Y, Z, 1);
            world.setBlockToAir(X, Y, Z);
            update(world, manager);
            require(state.getHunger() == paid, "Air charged");

            require(world.setBlock(X, Y, Z, Blocks.dirt), "Dirt placement failed");
            manager.onBlockClicked(X, Y, Z, 1);
            conditions.noProgress = true;
            update(world, manager);
            conditions.noProgress = false;
            state.setFoodState(0, 0, paid, 0, 0, 0);
            update(world, manager);
            require(state.getHunger() == paid, "No progress or no energy charged");
            manager.cancelDestroyingBlock(X, Y, Z);
            state.setFoodState(1, 1, 0, 0, 0, 0);
            manager.onBlockClicked(X, Y, Z, 1);
            for (int i = 1; i <= 42; i++) update(world, manager);
            paid = state.getHunger();
            require(Math.abs(paid - .42f) < .00001f, "Held shovel progress over 42 ticks");
            for (int i = 43; i <= 80; i++) update(world, manager);
            require(
                state.getHunger() == paid && world.getBlock(X, Y, Z) == Blocks.dirt,
                "Charged past completion while waiting for finish: " + state.getHunger());
            manager.uncheckedTryHarvestBlock(X, Y, Z);
            require(world.isAirBlock(X, Y, Z) && state.getHunger() == paid, "Finish packet charged again");

            require(world.setBlock(X, Y, Z, Blocks.dirt), "Pending test placement failed");
            state.setFoodState(1, 1, 0, 0, 0, 0);
            manager.onBlockClicked(X, Y, Z, 1);
            player.capabilities.disableDamage = true;
            update(world, manager);
            require(state.getHunger() == 0, "Damage exemption ignored");
            player.capabilities.disableDamage = false;
            manager.cancelDestroyingBlock(X, Y, Z);

            // 6 / (512 * .5) per sample. Click plus 42 updates crosses the completion threshold.
            manager.onBlockClicked(X, Y, Z, 1);
            update(world, manager);
            manager.uncheckedTryHarvestBlock(X, Y, Z);
            require(state.getHunger() == .01f && !world.isAirBlock(X, Y, Z), "Early finish query charged");
            for (int i = 2; i <= 42; i++) update(world, manager);
            require(
                world.isAirBlock(X, Y, Z) && Math.abs(state.getHunger() - .42f) < .00001f,
                "Pending finish must charge each valid update once");
            paid = state.getHunger();
            update(world, manager);
            require(state.getHunger() == paid, "Completed work charged twice");

            require(world.setBlock(X, Y, Z, Blocks.dirt), "Instant test placement failed");
            conditions.instant = true;
            conditions.cancelBreak = true;
            manager.onBlockClicked(X, Y, Z, 1);
            require(state.getHunger() == paid && !world.isAirBlock(X, Y, Z), "Cancelled instant break charged");
            conditions.cancelBreak = false;
            manager.onBlockClicked(X, Y, Z, 1);
            require(state.getHunger() == paid + .01f && world.isAirBlock(X, Y, Z), "Instant break charge missing");
            require(world.setBlock(X, Y, Z, Blocks.dirt), "Creative test placement failed");
            manager.setGameType(GameType.CREATIVE);
            manager.onBlockClicked(X, Y, Z, 1);
            require(state.getHunger() == paid + .01f && world.isAirBlock(X, Y, Z), "Creative break charged");
        } finally {
            MinecraftForge.EVENT_BUS.unregister(conditions);
            world.setBlockToAir(X, Y, Z);
            world.setBlockToAir(X, Y - 1, Z);
            world.getWorldInfo()
                .incrementTotalWorldTime(start);
            world.getGameRules()
                .setOrCreateGameRule("doTileDrops", drops);
        }
    }

    private static void next(WorldServer world) {
        world.getWorldInfo()
            .incrementTotalWorldTime(world.getTotalWorldTime() + 1L);
    }

    private static void update(WorldServer world, ItemInWorldManager manager) {
        next(world);
        manager.updateBlockRemoving();
    }

    public static final class Conditions {

        private final EntityPlayerMP player;
        private boolean noProgress, instant, cancelBreak;

        private Conditions(EntityPlayerMP player) {
            this.player = player;
        }

        @SubscribeEvent
        public void speed(BreakSpeed event) {
            if (event.entityPlayer != player) return;
            if (noProgress) event.setCanceled(true);
            if (instant) event.newSpeed = 512f;
        }

        @SubscribeEvent
        public void cancel(BreakEvent event) {
            if (cancelBreak && event.getPlayer() == player) event.setCanceled(true);
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
