package com.github.limingzxc.mitenewera.harvest.drop;

import java.util.Random;
import java.util.UUID;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.Explosion;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings.GameType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.world.BlockEvent.BreakEvent;
import net.minecraftforge.event.world.BlockEvent.HarvestDropsEvent;

import com.github.limingzxc.mitenewera.content.R196ContentItems;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/** Disposable server fixture. Only the isolated player's RNG is scripted. */
public final class GravelHarvestHostCheck
    implements com.github.limingzxc.mitenewera.testing.HostRuleTestRunner.AlternateRules {

    private static final int X = 56;
    private static final int Y = 240;
    private static final int Z = 56;

    @Override
    public String id() {
        return "C04-02-gravel-harvest";
    }

    @Override
    public void verify(HostTestContext context) {
        WorldServer world = (WorldServer) context.getWorld();
        world.getChunkFromBlockCoords(X, Z);
        require(world.isAirBlock(X, Y, Z) && world.isAirBlock(X, Y - 1, Z), "Expected empty gravel fixture site");
        Fixture fixture = new Fixture(world);
        boolean previous = world.getGameRules()
            .getGameRuleBooleanValue("doTileDrops");
        MinecraftForge.EVENT_BUS.register(fixture);
        try {
            world.setBlock(X, Y - 1, Z, Blocks.stone, 0, 2);
            world.getGameRules()
                .setOrCreateGameRule("doTileDrops", "true");
            fixture.verifyCandidates();
            fixture.verifyInterception();
            fixture.verifyDelegation();
            world.getGameRules()
                .setOrCreateGameRule("doTileDrops", "false");
            fixture.harvest(0, 0, false, new ItemStack(Items.flint), 0, 1, 0);
        } finally {
            MinecraftForge.EVENT_BUS.unregister(fixture);
            world.getGameRules()
                .setOrCreateGameRule("doTileDrops", Boolean.toString(previous));
            world.setBlockToAir(X, Y, Z);
            world.setBlockToAir(X, Y - 1, Z);
        }
    }

    public static final class Fixture {

        private final WorldServer world;
        private final ItemInWorldManager manager;
        private final EntityPlayerMP player;
        private final Draws draws = new Draws();
        private boolean cancelBreak;
        private boolean clear;
        private boolean replace;
        private HarvestDropsEvent event;
        private ItemStack candidate;
        private ItemStack spawned;

        private Fixture(WorldServer world) {
            this.world = world;
            MinecraftServer server = MinecraftServer.getServer();
            manager = new ItemInWorldManager(world);
            player = new EntityPlayerMP(server, world, new GameProfile(UUID.randomUUID(), "MNEHarvest"), manager) {

                @Override
                public Random getRNG() {
                    return draws;
                }
            };
            new NetHandlerPlayServer(server, new NetworkManager(false), player) {

                @Override
                public void sendPacket(Packet packet) {
                    // The fixture has no network peer.
                }
            };
            player.setPosition(X + 2.5, Y, Z + 0.5);
            manager.setGameType(GameType.SURVIVAL);
        }

        private void verifyCandidates() {
            for (int fortune : new int[] { 0, 3, 4 }) {
                harvest(0, fortune, false, new ItemStack(Blocks.gravel), 3);
                harvest(0, fortune, false, new ItemStack(R196ContentItems.copperNugget()), 2, 0, 1);
            }
            harvest(0, 0, false, new ItemStack(Items.flint), 0, 1, 0);
            harvest(0, 0, false, material("flint_fragment"), 1, 2, 15);
            harvest(2, 0, false, new ItemStack(Blocks.gravel, 1, 2), 11);
            ItemStack gold = new ItemStack(Items.gold_nugget);
            ItemStack quartz = material("quartz_shard");
            ItemStack[] minerals = { new ItemStack(R196ContentItems.copperNugget()), material("silver_nugget"), gold,
                material("obsidian_fragment"), material("emerald_shard"), material("diamond_shard"),
                material("mithril_nugget"), material("adamantium_nugget") };
            for (int depth = 0; depth < minerals.length; depth++) {
                int[] rolls = new int[Math.min(9, depth + 3)];
                if (depth < 7) rolls[rolls.length - 1] = 1;
                harvest(0, 0, false, minerals[depth], rolls);
                harvest(2, 0, false, depth >= 3 && depth <= 5 ? quartz : gold, rolls);
            }
            for (int metadata = 0; metadata <= 2; metadata++) {
                harvest(metadata, 0, true, new ItemStack(Blocks.gravel, 1, metadata == 2 ? 2 : 0));
            }
            harvest(1, 3, false, new ItemStack(Items.flint));
        }

        private void prepare(int metadata) {
            event = null;
            candidate = null;
            spawned = null;
            world.setBlock(X, Y, Z, Blocks.gravel, metadata, 2);
            require(
                world.getBlock(X, Y, Z) == Blocks.gravel && world.getBlockMetadata(X, Y, Z) == metadata,
                "Failed to prepare gravel");
        }

        private void harvest(int metadata, int fortune, boolean silk, ItemStack expected, int... rolls) {
            prepare(metadata);
            ItemStack tool = null;
            if (silk || fortune > 0) {
                tool = new ItemStack(Items.iron_shovel);
                tool.addEnchantment(silk ? Enchantment.silkTouch : Enchantment.fortune, silk ? 1 : fortune);
            }
            player.inventory.setInventorySlotContents(player.inventory.currentItem, tool);
            draws.start(fortune, rolls);
            require(manager.tryHarvestBlock(X, Y, Z) && world.isAirBlock(X, Y, Z), "Harvest refused");
            require(draws.index == rolls.length, "Missing player RNG draw");
            require(
                event != null && event.harvester == player
                    && event.isSilkTouching == silk
                    && event.fortuneLevel == fortune
                    && event.blockMetadata == metadata,
                "Lost Forge harvest context");
            equal(expected, candidate, "Forge candidate");
            if (clear || !world.getGameRules()
                .getGameRuleBooleanValue("doTileDrops")) {
                require(spawned == null, "Suppressed drops still spawned");
            } else {
                equal(replace ? new ItemStack(Items.stick, 2) : expected, spawned, "Spawn");
            }
        }

        private void verifyInterception() {
            prepare(0);
            cancelBreak = true;
            require(
                !manager.tryHarvestBlock(X, Y, Z) && world.getBlock(X, Y, Z) == Blocks.gravel
                    && event == null
                    && spawned == null,
                "Canceled break committed");
            cancelBreak = false;
            replace = true;
            harvest(0, 0, false, material("copper_nugget"), 0, 0, 2);
            replace = false;
            prepareAirRetry();
            clear = true;
            harvest(0, 0, false, material("flint_fragment"), 1, 1, 1);
            clear = false;
        }

        private void prepareAirRetry() {
            event = null;
            spawned = null;
            manager.tryHarvestBlock(X, Y, Z);
            require(event == null && spawned == null && world.isAirBlock(X, Y, Z), "Repeat paid out twice");
        }

        private void verifyDelegation() {
            prepare(2);
            Blocks.gravel.dropBlockAsItem(world, X, Y, Z, 2, 3);
            require(event != null && event.harvester == null, "Non-player gained a harvester");
            equal(new ItemStack(Items.flint), candidate, "Native Fortune III");
            equal(candidate, spawned, "Non-player");
            prepare(0);
            Explosion explosion = new Explosion(world, player, X, Y, Z, 1);
            explosion.isSmoking = true;
            explosion.affectedBlockPositions.add(new ChunkPosition(X, Y, Z));
            explosion.doExplosionB(false);
            require(
                world.isAirBlock(X, Y, Z) && event != null && event.harvester == null && event.dropChance == 1.0F,
                "Explosion did not delegate");
            require(
                candidate.getItem() == Items.flint || candidate.getItem() == new ItemStack(Blocks.gravel).getItem(),
                "Explosion paid a player mineral");
            equal(candidate, spawned, "Explosion");
        }

        @SubscribeEvent
        public void onBreak(BreakEvent broken) {
            if (cancelBreak && broken.world == world
                && broken.x == X
                && broken.y == Y
                && broken.z == Z
                && broken.getPlayer() == player) broken.setCanceled(true);
        }

        @SubscribeEvent
        public void onHarvest(HarvestDropsEvent drops) {
            if (drops.world != world || drops.x != X || drops.y != Y || drops.z != Z) return;
            require(drops.block == Blocks.gravel && event == null && drops.drops.size() == 1, "Duplicate harvest");
            event = drops;
            candidate = drops.drops.get(0)
                .copy();
            if (replace) drops.drops.set(0, new ItemStack(Items.stick, 2));
            if (clear) drops.drops.clear();
            equal(
                new ItemStack(Items.flint),
                Blocks.gravel.getDrops(world, X, Y, Z, 2, 3)
                    .get(0),
                "Nested query inherited player selection");
        }

        @SubscribeEvent
        public void onJoin(EntityJoinWorldEvent join) {
            if (join.world != world || !(join.entity instanceof EntityItem)
                || Math.floor(join.entity.posX) != X
                || Math.floor(join.entity.posY) != Y
                || Math.floor(join.entity.posZ) != Z) return;
            require(spawned == null, "Duplicate item spawn");
            spawned = ((EntityItem) join.entity).getEntityItem()
                .copy();
            join.setCanceled(true);
        }
    }

    private static final class Draws extends Random {

        private static final long serialVersionUID = 1L;
        private int[] rolls = new int[0];
        private int index;
        private int entryBound;

        private void start(int fortune, int[] rolls) {
            this.rolls = rolls;
            index = 0;
            entryBound = fortune == 0 ? 12 : 6;
        }

        @Override
        public int nextInt(int bound) {
            require(index < rolls.length, "Unexpected player roll " + bound);
            int expected = index == 0 ? entryBound : index == 2 && rolls[1] > 0 ? 16 : 3;
            require(bound == expected, "Wrong RNG bound " + bound);
            return rolls[index++];
        }
    }

    private static ItemStack material(String id) {
        return new ItemStack(R196ContentItems.requireItem(id));
    }

    private static void equal(ItemStack expected, ItemStack actual, String path) {
        require(ItemStack.areItemStacksEqual(expected, actual), path + " expected " + expected + ", got " + actual);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
