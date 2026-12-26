package com.github.limingzxc.mitenewera.network.client;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;

import com.github.limingzxc.mitenewera.network.PlayerStateNetwork;
import com.github.limingzxc.mitenewera.network.SnapshotReceiver;
import com.github.limingzxc.mitenewera.network.SnapshotRequest;
import com.github.limingzxc.mitenewera.testing.pair.PairSnapshots;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent.ClientTickEvent;
import cpw.mods.fml.common.gameevent.TickEvent.Phase;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Must only be called from ClientProxy. */
@SideOnly(Side.CLIENT)
public final class PlayerStateClientModule {

    private static boolean registered;
    static final SnapshotReceiver RECEIVER = new SnapshotReceiver();

    private PlayerStateClientModule() {}

    public static synchronized void register() {
        if (registered) return;
        PlayerStateNetwork.registerClientHandler();
        FMLCommonHandler.instance()
            .bus()
            .register(new PlayerStateClientModule());
        registered = true;
    }

    /** A login snapshot may arrive before the local entity; ask again on the game thread. */
    @SubscribeEvent
    public void onClientTick(ClientTickEvent event) {
        if (event.phase != Phase.END) return;
        Minecraft minecraft = Minecraft.getMinecraft();
        EntityPlayer player = minecraft.thePlayer;
        if (player == null) {
            RECEIVER.disconnect();
            return;
        }
        SnapshotRequest request = RECEIVER
            .tick(minecraft.getNetHandler(), player, player.getEntityId(), player.dimension);
        PairSnapshots.clientTick(player, request);
        if (request != null) PlayerStateNetwork.channel()
            .sendToServer(request);
    }
}
