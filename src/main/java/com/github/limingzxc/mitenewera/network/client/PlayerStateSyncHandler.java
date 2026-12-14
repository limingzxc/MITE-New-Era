package com.github.limingzxc.mitenewera.network.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetHandlerPlayClient;

import com.github.limingzxc.mitenewera.network.PlayerStateSyncMessage;
import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.progression.ProgressionBridge;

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
        Minecraft.getMinecraft()
            .func_152344_a(new Runnable() {

                @Override
                public void run() {
                    Minecraft minecraft = Minecraft.getMinecraft();
                    if (minecraft.getNetHandler() == connection && minecraft.thePlayer != null
                        && message.targets(minecraft.thePlayer.getEntityId(), minecraft.thePlayer.dimension)) {
                        PlayerState state = PlayerStateModule.getOrCreate(minecraft.thePlayer);
                        state.applySnapshot(message.getState());
                        if (ProgressionBridge.isEnabled()) {
                            ProgressionBridge.projectVanillaFields(minecraft.thePlayer, state);
                        }
                        PlayerStateClientModule.snapshotApplied();
                    }
                }
            });
        return null;
    }
}
