package com.github.limingzxc.mitenewera.player.action;

import java.util.UUID;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.client.C03PacketPlayer.C04PacketPlayerPosition;
import net.minecraft.network.play.client.C0BPacketEntityAction;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.world.WorldServer;

import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.metabolism.FoodStatsBridge;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

import cpw.mods.fml.common.network.handshake.NetworkDispatcher;
import cpw.mods.fml.common.network.internal.FMLProxyPacket;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;

/** C04 through the transformed server handler, with a real floor, roof and collision rollback. */
public final class GroundMovementHostCheck implements HostRuleCheck {

    private static final int Y = 250;
    private static final int Z = 3;

    @Override
    public String id() {
        return "B06-10-ground-movement";
    }

    @Override
    public void verify(HostTestContext context) throws Exception {
        require(FoodStatsBridge.isEnabled() && context.getWorld() instanceof WorldServer, "Opt-in server required");
        WorldServer world = (WorldServer) context.getWorld();
        for (int x = 1; x <= 6; x++) {
            for (int y = Y - 1; y <= Y + 3; y++) {
                require(world.getBlock(x, y, Z) == Blocks.air, "Test lane must be empty");
            }
        }
        String previous = System.getProperty(FoodStatsBridge.ENABLE_PROPERTY);
        Fixture fixture = new Fixture(world);
        try {
            for (int x = 1; x <= 6; x++) {
                world.setBlock(x, Y - 1, Z, Blocks.stone, 0, 2);
                world.setBlock(x, Y + 3, Z, Blocks.stone, 0, 2);
            }
            fixture.mealAndMovement();
            fixture.jumps();
            fixture.exchange();
            fixture.exclusions(world);
            fixture.vanilla();
        } finally {
            if (previous == null) System.clearProperty(FoodStatsBridge.ENABLE_PROPERTY);
            else System.setProperty(FoodStatsBridge.ENABLE_PROPERTY, previous);
            for (int x = 1; x <= 6; x++) {
                world.setBlock(x, Y - 1, Z, Blocks.air, 0, 2);
                world.setBlock(x, Y, Z, Blocks.air, 0, 2);
                world.setBlock(x, Y + 3, Z, Blocks.air, 0, 2);
            }
            fixture.channel.finish();
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError("B06-10: " + message);
    }

    private static final class Fixture {

        private final EntityPlayerMP player;
        private final PlayerState state;
        private final EmbeddedChannel channel;
        private final NetHandlerPlayServer handler;
        private int corrections;
        private int snapshots;

        private Fixture(WorldServer world) {
            MinecraftServer server = MinecraftServer.getServer();
            player = new EntityPlayerMP(
                server,
                world,
                new GameProfile(UUID.randomUUID(), "MNEGround"),
                new ItemInWorldManager(world));
            player.setHealth(player.getMaxHealth());
            state = PlayerStateModule.get(player);
            NetworkManager network = new NetworkManager(false);
            channel = new EmbeddedChannel(network);
            handler = new NetHandlerPlayServer(server, network, player) {

                @Override
                public void sendPacket(Packet packet) {
                    if (packet instanceof S08PacketPlayerPosLook) corrections++;
                }
            };
            channel.attr(NetworkDispatcher.FML_DISPATCHER)
                .set(new NetworkDispatcher(network, server.getConfigurationManager()) {

                    @Override
                    public void sendProxy(FMLProxyPacket packet) {
                        snapshots++;
                        packet.payload()
                            .release();
                    }
                });
        }

        private void sprint(boolean allowed) throws Exception {
            PacketBuffer data = new PacketBuffer(Unpooled.buffer());
            try {
                data.writeInt(player.getEntityId())
                    .writeByte(4)
                    .writeInt(0);
                C0BPacketEntityAction request = new C0BPacketEntityAction();
                request.readPacketData(data);
                handler.processEntityAction(request);
                require(player.isSprinting() == allowed, "Unexpected C0B sprint result");
            } finally {
                data.release();
            }
        }

        private void position(double x, boolean ground) throws Exception {
            position(x, Y, ground);
        }

        private void position(double x, double y, boolean ground) throws Exception {
            player.motionX = player.motionY = player.motionZ = 0;
            PacketBuffer data = new PacketBuffer(Unpooled.buffer());
            try {
                data.writeDouble(x)
                    .writeDouble(y)
                    .writeDouble(y + 1.62)
                    .writeDouble(Z + .5)
                    .writeBoolean(ground);
                C04PacketPlayerPosition packet = new C04PacketPlayerPosition();
                packet.readPacketData(data);
                handler.processPlayer(packet);
            } finally {
                data.release();
            }
        }

        private float exhaustion() {
            NBTTagCompound tag = new NBTTagCompound();
            player.getFoodStats()
                .writeNBT(tag);
            require(tag.hasKey("foodExhaustionLevel"), "Missing vanilla exhaustion");
            return tag.getFloat("foodExhaustionLevel");
        }

        // The handler itself runs one onUpdateEntity before the movement checks, even on collision rollback.
        private void checkMove(double x, boolean ground, float cost, boolean rollback) throws Exception {
            double from = player.posX;
            int before = corrections;
            int sent = snapshots;
            float vanilla = exhaustion();
            float expected = state.getHunger();
            if (!player.capabilities.isCreativeMode && !player.capabilities.disableDamage) expected += .002f;
            expected += cost;
            position(x, ground);
            require(corrections == before + (rollback ? 1 : 0), "Unexpected position correction at " + x);
            require(player.posX == (rollback ? from : x) && player.posY == Y, "Unexpected server position at " + x);
            require(state.getHunger() == expected, "At " + x + " expected " + expected + ", got " + state.getHunger());
            require(exhaustion() == vanilla, "Ground movement leaked vanilla exhaustion at " + x);
            require(snapshots == sent, "Movement alone must not send a food snapshot");
        }

        private void mealAndMovement() throws Exception {
            handler.setPlayerLocation(1.5, Y, Z + .5, 0, 0);
            checkMove(1.5, true, 0, false);
            state.setFoodState(0, 0, 0, 0, 0, 0);
            sprint(false);
            ItemStack apple = new ItemStack(Items.apple, 2);
            player.inventory.setInventorySlotContents(player.inventory.currentItem, apple);
            player.theItemInWorldManager.tryUseItem(player, player.worldObj, apple);
            for (int i = 0; i < 32; i++) {
                player.motionX = player.motionY = player.motionZ = 0;
                player.onUpdateEntity();
            }
            require(apple.stackSize == 1 && state.getSatiation() == 2 && state.getNutrition() == 1, "Apple intake");
            checkMove(2.5, true, .01f, false);
            checkMove(2.5, true, 0, false);
            checkMove(2.5049, true, 0, false);
            checkMove(2.5099, true, .0001f, false);
            checkMove(2.5, true, .0001f, false);
            sprint(true);
            checkMove(3.5, true, 5 * .01f, false);
            checkMove(2.5, true, 5 * .01f, false);
        }

        private void exchange() throws Exception {
            state.setFoodState(0, 1, 3.96f, 0, 0, 0);
            checkMove(3.5, true, 5 * .01f, false);
            require(state.getNutrition() == 1 && player.isSprinting(), "Ground fee exchanged food too early");
            float expected = state.getHunger() + .002f - 4;
            int sent = snapshots;
            player.getFoodStats()
                .onUpdate(player);
            require(!state.hasFoodEnergy() && state.getHunger() == expected, "Expected one B07 exchange");
            require(snapshots == sent + 1 && !player.isSprinting(), "Expected one empty snapshot and sprint stop");
            sprint(false);
        }

        private void jumps() throws Exception {
            float expected = state.getHunger();
            float vanilla = exhaustion();
            for (boolean running : new boolean[] { true, false }) {
                player.setSprinting(running);
                position(2.5, Y + .38, false);
                expected += .002f;
                expected += running ? .8f : .2f;
                require(state.getHunger() == expected && exhaustion() == vanilla, "Jump edge");
                position(2.5, Y + .6, false);
                expected += .002f;
                require(state.getHunger() == expected, "Second airborne packet charged twice");
                position(2.5, Y, true);
                expected += .002f;
                require(state.getHunger() == expected, "Landing charged a jump");
            }
            sprint(true);
        }

        private void exclusions(WorldServer world) throws Exception {
            state.setFoodState(2, 1, 0, 0, 0, 0);
            world.setBlock(4, Y, Z, Blocks.stone, 0, 2);
            checkMove(4.5, true, 0, true);
            checkMove(3.5, true, 0, false);
            world.setBlock(4, Y, Z, Blocks.air, 0, 2);
            checkMove(4.5, true, .01f, false);
            world.setBlock(5, Y - 1, Z, Blocks.air, 0, 2);
            checkMove(5.5, false, 0, false);
            checkMove(5.4, true, 0, false);
            world.setBlock(5, Y - 1, Z, Blocks.stone, 0, 2);
            player.capabilities.isCreativeMode = true;
            checkMove(4.5, true, 0, false);
            player.capabilities.isCreativeMode = false;
            player.capabilities.disableDamage = true;
            checkMove(3.5, true, 0, false);
            player.capabilities.disableDamage = false;
            world.setBlock(2, Y, Z, Blocks.water, 0, 2);
            float expected = state.getHunger() + .002f + .015f;
            position(2.5, true);
            require(
                player.posX == 2.5 && state.getHunger() == expected,
                "Water entry should only incur a swimming fee");
            world.setBlock(2, Y, Z, Blocks.air, 0, 2);
        }

        private void vanilla() throws Exception {
            System.setProperty(FoodStatsBridge.ENABLE_PROPERTY, "false");
            float before = exhaustion();
            NBTTagCompound original = state.toNBT();
            position(3.5, true);
            require(player.posX == 3.5 && original.equals(state.toNBT()), "Disabled bridge wrote MITE state");
            require(exhaustion() > before, "Disabled bridge suppressed vanilla walking exhaustion");
            before = exhaustion();
            sprint(true);
            position(4.5, true);
            require(player.posX == 4.5 && original.equals(state.toNBT()), "Disabled sprint wrote MITE state");
            require(exhaustion() > before, "Disabled bridge suppressed vanilla sprint exhaustion");
        }
    }
}
