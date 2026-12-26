package com.github.limingzxc.mitenewera.player;

import java.util.Arrays;
import java.util.UUID;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent.Clone;

import com.github.limingzxc.mitenewera.network.PlayerStateNetwork;
import com.github.limingzxc.mitenewera.network.PlayerStateSyncMessage;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

/** Isolated real server entities; does not log in clients or mutate an operator's character. */
public final class PlayerStateHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "A03-player-state-host";
    }

    @Override
    public void verify(HostTestContext context) {
        if (!(context.getWorld() instanceof WorldServer)) throw new AssertionError("A real server world is required");
        WorldServer world = (WorldServer) context.getWorld();
        EntityPlayerMP original = createPlayer(world);
        PlayerState attached = PlayerStateModule.get(original);
        require(attached != null && attached.getOwner() == original, "EntityConstructing must attach and bind state");
        require(PlayerStateModule.getOrCreate(original) == attached, "Repeated attachment must keep one owner");
        require(!PlayerStateNetwork.sendTo(original, attached), "Missing connection must reject a snapshot");
        new NetHandlerPlayServer(MinecraftServer.getServer(), new NetworkManager(false), original);
        require(!PlayerStateNetwork.sendTo(original, attached), "Handler with no channel must reject a snapshot");
        attached.setFoodState(4, 2, 3.9f, 1.25f, .8f, .3f);
        attached.setLongTermNutrition(0, 1234, 96000);
        attached.setInsulinResistance(95999, 2);
        attached.setLastSkillLearningDay(123456789L);
        attached.setSkillIds(Arrays.asList("mining", "combat"));

        NBTTagCompound savedEntityData = new NBTTagCompound();
        original.writeToNBT(savedEntityData);
        EntityPlayerMP reloadedPlayer = createPlayer(world);
        reloadedPlayer.readFromNBT(savedEntityData);
        require(
            attached.toNBT()
                .equals(
                    PlayerStateModule.get(reloadedPlayer)
                        .toNBT()),
            "State changed through real Entity NBT save/load");

        EntityPlayerMP dimensionClone = createPlayer(world);
        MinecraftForge.EVENT_BUS.post(new Clone(dimensionClone, original, false));
        require(
            attached.toNBT()
                .equals(
                    PlayerStateModule.get(dimensionClone)
                        .toNBT()),
            "Forge dimension Clone did not copy the complete state");
        require(
            PlayerStateModule.get(dimensionClone)
                .getOwner() == dimensionClone,
            "Clone state must stay bound to the new entity");

        EntityPlayerMP deathClone = createPlayer(world);
        MinecraftForge.EVENT_BUS.post(new Clone(deathClone, original, true));
        PlayerState expectedDeath = PlayerState.createNewPlayer();
        expectedDeath.copyForClone(attached, PlayerState.CloneKind.DEATH);
        require(
            expectedDeath.toNBT()
                .equals(
                    PlayerStateModule.get(deathClone)
                        .toNBT()),
            "Forge death Clone did not preserve only the documented long-term fields");

        if (context.getPlayer() != null) {
            PlayerState live = PlayerStateModule.get(context.getPlayer());
            require(live != null && live.getOwner() == context.getPlayer(), "Connected player has no bound state");
        }

        PlayerStateSyncMessage outgoing = new PlayerStateSyncMessage(
            original.getEntityId(),
            original.dimension,
            attached.toNBT());
        ByteBuf buffer = Unpooled.buffer();
        PlayerStateSyncMessage incoming = new PlayerStateSyncMessage();
        try {
            outgoing.toBytes(buffer);
            incoming.fromBytes(buffer);
            require(
                incoming.targets(original.getEntityId(), original.dimension),
                "Snapshot target changed on the wire");
            if (!attached.toNBT()
                .equals(incoming.getState())) {
                throw new AssertionError("Player-state snapshot changed during encode/decode");
            }
        } finally {
            buffer.release();
        }
    }

    private static EntityPlayerMP createPlayer(WorldServer world) {
        return new EntityPlayerMP(
            MinecraftServer.getServer(),
            world,
            new GameProfile(UUID.randomUUID(), "MNEHostFixture"),
            new ItemInWorldManager(world));
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
