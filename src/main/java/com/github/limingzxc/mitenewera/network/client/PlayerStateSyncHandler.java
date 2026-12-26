package com.github.limingzxc.mitenewera.network.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.entity.player.EntityPlayer;

import com.github.limingzxc.mitenewera.network.PlayerStateSyncMessage;
import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.metabolism.FoodStatsBridge;
import com.github.limingzxc.mitenewera.player.progression.ProgressionBridge;
import com.github.limingzxc.mitenewera.testing.pair.PairSnapshots;

import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Applies the authoritative snapshot on the Minecraft client thread. */
@SideOnly(Side.CLIENT)
public final class PlayerStateSyncHandler implements IMessageHandler<PlayerStateSyncMessage, PlayerStateSyncMessage> {

    @Override
    public PlayerStateSyncMessage onMessage(final PlayerStateSyncMessage message, MessageContext context) {
        final NetHandlerPlayClient connection = context.getClientHandler();
        final Thread callback = Thread.currentThread();
        Minecraft.getMinecraft()
            .func_152344_a(() -> {
                Minecraft minecraft = Minecraft.getMinecraft();
                EntityPlayer player = minecraft.thePlayer;
                if (player == null || minecraft.getNetHandler() != connection) return;
                boolean applied = PlayerStateClientModule.RECEIVER
                    .apply(connection, player, player.getEntityId(), player.dimension, message, () -> {
                        PlayerState state = PlayerStateModule.getOrCreate(player);
                        state.applyClientSnapshot(message.getState());
                        if (FoodStatsBridge.isEnabled()) {
                            FoodStatsBridge.projectVanillaFields(state, (FoodStatsBridge.Access) player.getFoodStats());
                        }
                        if (ProgressionBridge.isEnabled()) ProgressionBridge.projectVanillaFields(player, state);
                    });
                PairSnapshots.received(callback, player, message, applied);
            });
        return null;
    }
}
