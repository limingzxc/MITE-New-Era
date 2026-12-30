package com.github.limingzxc.mitenewera.testing;

import java.util.Arrays;
import java.util.Random;
import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings.GameType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.world.BlockEvent.BreakEvent;

import com.github.limingzxc.mitenewera.network.PlayerStateSyncMessage;
import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.mojang.authlib.GameProfile;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.network.handshake.NetworkDispatcher;
import cpw.mods.fml.common.network.internal.FMLProxyPacket;
import io.netty.buffer.ByteBuf;
import io.netty.channel.embedded.EmbeddedChannel;

/** Bounded host work area, a real MP player and a loopback FML snapshot reader. */
public final class SurvivalFixture implements AutoCloseable {

    public final WorldServer world;
    public final EntityPlayerMP player;
    public final ItemInWorldManager manager;
    public final PlayerState state;
    public final PlayerState client = PlayerState.createNewPlayer();
    public final int x = 96, y = 240, z = 96;
    public int orbs;
    public final java.util.List<EntityXPOrb> awards = new java.util.ArrayList<>();
    public int spawned;
    public boolean cancel;
    public ItemStack drop;
    public final java.util.List<EntityItem> drops = new java.util.ArrayList<>();
    public final Random random = new Random(301L);
    private final EmbeddedChannel channel;
    private final long initialTime;

    public SurvivalFixture(HostTestContext context) {
        world = (WorldServer) context.getWorld();
        world.getChunkFromBlockCoords(x, z);
        initialTime = world.getTotalWorldTime();
        for (int i = 0; i <= 4; i++)
            for (int j = -1; j <= 1; j++) require(world.isAirBlock(x + i, y + j, z), "Occupied survival fixture");
        MinecraftServer server = MinecraftServer.getServer();
        manager = new ItemInWorldManager(world);
        player = new EntityPlayerMP(server, world, new GameProfile(UUID.randomUUID(), "MNEStart"), manager) {

            @Override
            public Random getRNG() {
                return random;
            }
        };
        NetworkManager network = new NetworkManager(false);
        channel = new EmbeddedChannel(network);
        new NetHandlerPlayServer(server, network, player) {

            @Override
            public void sendPacket(Packet packet) {}
        };
        channel.attr(NetworkDispatcher.FML_DISPATCHER)
            .set(new NetworkDispatcher(network, server.getConfigurationManager()) {

                @Override
                public void sendProxy(FMLProxyPacket packet) {
                    ByteBuf payload = packet.payload();
                    try {
                        require(payload.readByte() == 0, "Unexpected discriminator");
                        PlayerStateSyncMessage incoming = new PlayerStateSyncMessage();
                        incoming.fromBytes(payload);
                        require(
                            incoming.targets(player.getEntityId(), player.dimension),
                            "Snapshot addressed to another player");
                        client.applySnapshot(incoming.getState());
                    } finally {
                        payload.release();
                    }
                }
            });
        manager.setGameType(GameType.SURVIVAL);
        player.setPosition(x + .5, y, z + 2.5);
        player.onGround = true;
        state = PlayerStateModule.get(player);
        player.openContainer = player.inventoryContainer;
        MinecraftForge.EVENT_BUS.register(this);
        for (int i = 0; i <= 4; i++) world.setBlock(x + i, y - 1, z, Blocks.stone, 0, 2);
    }

    public void next() {
        world.getWorldInfo()
            .incrementTotalWorldTime(world.getTotalWorldTime() + 1);
    }

    public void block(Block b, int meta) {
        drops.clear();
        drop = null;
        spawned = 0;
        world.setBlock(x, y, z, b, meta, 2);
        require(world.getBlock(x, y, z) == b && world.getBlockMetadata(x, y, z) == meta, "Fixture block refused");
    }

    public void clear() {
        Arrays.fill(player.inventory.mainInventory, null);
        player.inventory.setItemStack(null);
    }

    public int count(Item item) {
        int total = 0;
        for (ItemStack stack : player.inventory.mainInventory)
            if (stack != null && stack.getItem() == item) total += stack.stackSize;
        return total;
    }

    public void equip(ItemStack stack) {
        player.inventory.setInventorySlotContents(player.inventory.currentItem, stack);
    }

    @SubscribeEvent
    public void onBreak(BreakEvent event) {
        if (cancel && event.getPlayer() == player) event.setCanceled(true);
    }

    @SubscribeEvent
    public void onPlace(net.minecraftforge.event.world.BlockEvent.PlaceEvent event) {
        if (cancel && event.player == player) event.setCanceled(true);
    }

    @SubscribeEvent
    public void onJoin(EntityJoinWorldEvent event) {
        if (event.world != world || event.entity.posX < x - 1
            || event.entity.posX > x + 6
            || event.entity.posY < y - 2
            || event.entity.posY > y + 3
            || event.entity.posZ < z - 1
            || event.entity.posZ > z + 4) return;
        if (event.entity instanceof EntityItem) {
            drops.add((EntityItem) event.entity);
            drop = ((EntityItem) event.entity).getEntityItem()
                .copy();
            spawned++;
            event.setCanceled(true);
        } else if (event.entity instanceof EntityXPOrb) {
            awards.add((EntityXPOrb) event.entity);
            orbs += ((EntityXPOrb) event.entity).getXpValue();
            event.setCanceled(true);
        }
    }

    @Override
    public void close() {
        try {
            for (int i = 0; i <= 4; i++) for (int j = 1; j >= -1; j--) world.setBlockToAir(x + i, y + j, z);
        } finally {
            world.getWorldInfo()
                .incrementTotalWorldTime(initialTime);
            MinecraftForge.EVENT_BUS.unregister(this);
            channel.finish();
        }
    }

    public static void require(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
}
