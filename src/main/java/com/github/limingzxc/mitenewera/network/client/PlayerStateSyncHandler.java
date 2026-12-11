package com.github.limingzxc.mitenewera.network.client;

import net.minecraft.client.Minecraft;

import com.github.limingzxc.mitenewera.network.PlayerStateSyncMessage;
import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;

import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Applies the authoritative snapshot on the Minecraft client thread. */
@SideOnly(Side.CLIENT)
public final class PlayerStateSyncHandler implements IMessageHandler<PlayerStateSyncMessage, PlayerStateSyncMessage> {

    @Override
    public PlayerStateSyncMessage onMessage(final PlayerStateSyncMessage message, MessageContext context) {
        Minecraft.getMinecraft()
            .func_152344_a(new Runnable() {

                @Override
                public void run() {
                    if (Minecraft.getMinecraft().thePlayer != null) {
                        PlayerState state = PlayerStateModule.getOrCreate(Minecraft.getMinecraft().thePlayer);
                        state.readFromNBT(message.getState());
                    }
                }
            });
        return null;
    }
}
