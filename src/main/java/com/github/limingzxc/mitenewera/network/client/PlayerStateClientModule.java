package com.github.limingzxc.mitenewera.network.client;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;

import com.github.limingzxc.mitenewera.network.PlayerStateNetwork;
import com.github.limingzxc.mitenewera.network.SnapshotRequest;
import com.github.limingzxc.mitenewera.network.SnapshotRetrySchedule;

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
    private static final SnapshotRetrySchedule RETRY = new SnapshotRetrySchedule();
    private static EntityPlayer previousPlayer;
    private static int previousDimension;

    private PlayerStateClientModule() {}

    public static synchronized void register() {
        if (registered) return;
        PlayerStateNetwork.registerClientHandler();
        FMLCommonHandler.instance()
            .bus()
            .register(new PlayerStateClientModule());
        registered = true;
    }

    static void snapshotApplied() {
        RETRY.stop();
    }

    /** A login snapshot may arrive before the local entity; ask again on the game thread. */
    @SubscribeEvent
    public void onClientTick(ClientTickEvent event) {
        if (event.phase != Phase.END) return;
        Minecraft minecraft = Minecraft.getMinecraft();
        EntityPlayer player = minecraft.thePlayer;
        if (player == null || minecraft.getNetHandler() == null) {
            previousPlayer = null;
            RETRY.stop();
            return;
        }
        if (player != previousPlayer || player.dimension != previousDimension) {
            previousPlayer = player;
            previousDimension = player.dimension;
            RETRY.restart();
        }
        if (RETRY.shouldRequestThisTick()) {
            PlayerStateNetwork.channel()
                .sendToServer(new SnapshotRequest());
        }
    }
}
