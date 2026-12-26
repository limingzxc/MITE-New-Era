package com.github.limingzxc.mitenewera.trial;

import java.util.List;
import java.util.Random;
import java.util.UUID;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.Explosion;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings.GameType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.BlockEvent.HarvestDropsEvent;

import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/** C05-02. Exercise the Forge block phase only, with one predetermined target in a disposable world. */
public final class CopperOreExplosionCheck implements HostRuleCheck {

    private static final int X = 11, Y = 236, Z = 11;

    @Override
    public String id() {
        return "C05-02-copper-ore-explosion";
    }

    @Override
    public void verify(HostTestContext context) {
        WorldServer world = (WorldServer) context.getWorld();
        require(
            Boolean.getBoolean("mitenewera.runHostTests") && world.provider.dimensionId == 0,
            "Expected disposable overworld");
        require(
            world.getBlock(X, Y, Z) == Blocks.air && world.getBlock(X, Y - 1, Z) == Blocks.air
                && world.getTileEntity(X, Y, Z) == null
                && world.getTileEntity(X, Y - 1, Z) == null
                && drops(world, EntityItem.class).isEmpty()
                && drops(world, EntityXPOrb.class).isEmpty(),
            "Occupied ore test area");
        MinecraftServer server = MinecraftServer.getServer();
        EntityPlayerMP player = new EntityPlayerMP(
            server,
            world,
            new GameProfile(UUID.randomUUID(), "MNEReclaim"),
            new ItemInWorldManager(world));
        new NetHandlerPlayServer(server, new NetworkManager(false), player);
        player.theItemInWorldManager.setGameType(GameType.SURVIVAL);
        player.setPosition(X + 2.5, Y, Z + .5);
        String previous = world.getGameRules()
            .getGameRuleStringValue("doTileDrops");
        try {
            world.getGameRules()
                .setOrCreateGameRule("doTileDrops", "true");
            require(world.setBlock(X, Y - 1, Z, Blocks.stone), "Missing support");
            for (int origin : new int[] { 0, 1 }) {
                check(world, player, origin, 0, .5f, true);
                check(world, player, origin, 0, Math.nextUp(.5f), false);
            }
            // Forge explosions use Fortune zero. Verify placed-ore suppression separately with a real pick.
            for (int fortune : new int[] { 0, 3 }) check(world, player, 1, fortune, null, true);
        } finally {
            world.getGameRules()
                .setOrCreateGameRule("doTileDrops", previous);
            world.setBlockToAir(X, Y, Z);
            world.setBlockToAir(X, Y - 1, Z);
            for (EntityItem item : drops(world, EntityItem.class)) world.removePlayerEntityDangerously(item);
            for (EntityXPOrb orb : drops(world, EntityXPOrb.class)) world.removePlayerEntityDangerously(orb);
        }
    }

    private static void check(WorldServer world, EntityPlayerMP player, int origin, int fortune, Float roll,
        boolean expectItem) {
        int raw = PlayerStateModule.getOrCreate(player)
            .getRawXp();
        int total = player.experienceTotal;
        if (origin == 0) require(world.setBlock(X, Y, Z, CopperOre.BLOCK, 0, 2), "Natural sample failed");
        else {
            ItemStack stack = new ItemStack(CopperOre.BLOCK);
            player.setCurrentItemOrArmor(0, stack);
            require(
                player.theItemInWorldManager.activateBlockOrUseItem(player, world, stack, X, Y - 1, Z, 1, .5f, 1f, .5f)
                    && stack.stackSize == 0,
                "Survival placement did not consume one ore");
        }
        require(
            world.getBlock(X, Y, Z) == CopperOre.BLOCK && world.getBlockMetadata(X, Y, Z) == origin,
            "Incorrect source before removal");
        HarvestTrace trace = new HarvestTrace(world);
        MinecraftForge.EVENT_BUS.register(trace);
        try {
            if (roll == null) {
                ItemStack pick = new ItemStack(Items.iron_pickaxe);
                if (fortune > 0) pick.addEnchantment(Enchantment.fortune, fortune);
                player.setCurrentItemOrArmor(0, pick);
                require(player.theItemInWorldManager.tryHarvestBlock(X, Y, Z), "Placed ore harvest failed");
            } else {
                Explosion explosion = new Explosion(world, null, X + .5, Y + .5, Z + .5, 2f);
                explosion.affectedBlockPositions.add(new ChunkPosition(X, Y, Z));
                Random previous = world.rand;
                world.rand = new FixedRoll(roll);
                try {
                    explosion.doExplosionB(false);
                    require(world.isAirBlock(X, Y, Z) && trace.calls == 1, "First removal failed");
                    explosion.doExplosionB(false);
                } finally {
                    world.rand = previous;
                }
            }
            HarvestDropsEvent event = trace.event;
            require(
                world.isAirBlock(X, Y, Z) && trace.calls == 1
                    && event.blockMetadata == origin
                    && event.harvester == (roll == null ? player : null)
                    && !event.isSilkTouching
                    && event.fortuneLevel == fortune
                    && event.dropChance == (roll == null ? 1f : .5f)
                    && event.drops.size() == 1
                    && ordinary(event.drops.get(0)),
                "Wrong harvest source, chance or candidate count");
            require(
                drops(world, EntityXPOrb.class).isEmpty() && player.experienceTotal == total
                    && PlayerStateModule.get(player)
                        .getRawXp() == raw,
                "Unexpected mineral XP");
            List<EntityItem> items = drops(world, EntityItem.class);
            require(
                items.size() == (expectItem ? 1 : 0),
                "Unexpected drop count for source " + origin + ", roll " + roll);
            for (EntityItem item : items) {
                require(!item.isDead && ordinary(item.getEntityItem()), "Wrong spawned ore");
                world.removePlayerEntityDangerously(item);
            }
        } finally {
            MinecraftForge.EVENT_BUS.unregister(trace);
        }
    }

    private static boolean ordinary(ItemStack stack) {
        return ItemStack.areItemStacksEqual(stack, new ItemStack(CopperOre.BLOCK));
    }

    private static <T extends Entity> List<T> drops(WorldServer world, Class<T> type) {
        return world
            .getEntitiesWithinAABB(type, AxisAlignedBB.getBoundingBox(X - 1, Y - 1, Z - 1, X + 2, Y + 2, Z + 2));
    }

    public static final class HarvestTrace {

        private final WorldServer world;
        private int calls;
        private HarvestDropsEvent event;

        private HarvestTrace(WorldServer world) {
            this.world = world;
        }

        @SubscribeEvent
        public void harvest(HarvestDropsEvent value) {
            if (value.world != world || value.block != CopperOre.BLOCK || value.x != X || value.y != Y || value.z != Z)
                return;
            calls++;
            event = value;
        }
    }

    private static final class FixedRoll extends Random {

        private static final long serialVersionUID = 1L;
        private final float value;

        private FixedRoll(float value) {
            super(0L);
            this.value = value;
        }

        @Override
        public float nextFloat() {
            return value;
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
