package com.github.limingzxc.mitenewera.harvest.drop;

import java.util.Random;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.init.Blocks;
import net.minecraft.network.NetworkManager;
import net.minecraft.profiler.Profiler;
import net.minecraft.util.Session;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.world.BlockEvent.HarvestDropsEvent;
import net.minecraftforge.event.world.WorldEvent;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public final class GravelHarvestClientCheck {

    private int effects;

    public static void verify() {
        Minecraft mc = Minecraft.getMinecraft();
        NetHandlerPlayClient handler = new NetHandlerPlayClient(mc, null, new NetworkManager(true));
        WorldClient world = new WorldClient(
            handler,
            new WorldSettings(0L, WorldSettings.GameType.SURVIVAL, false, false, WorldType.DEFAULT),
            0,
            EnumDifficulty.NORMAL,
            new Profiler());
        GravelHarvestClientCheck observer = new GravelHarvestClientCheck();
        try {
            EntityPlayerSP player = new EntityPlayerSP(
                mc,
                world,
                new Session("", "00000000000000000000000000000002", "", "legacy"),
                0) {

                @Override
                public Random getRNG() {
                    throw new AssertionError("Client requested gravel selection");
                }
            };
            MinecraftForge.EVENT_BUS.register(observer);
            Blocks.gravel.harvestBlock(world, player, 0, 80, 0, 0);
            if (observer.effects != 0) throw new AssertionError("Client committed gravel drops");
        } finally {
            MinecraftForge.EVENT_BUS.unregister(observer);
            MinecraftForge.EVENT_BUS.post(new WorldEvent.Unload(world));
            handler.cleanup();
        }
    }

    @SubscribeEvent
    public void onHarvest(HarvestDropsEvent event) {
        effects++;
    }

    @SubscribeEvent
    public void onJoin(EntityJoinWorldEvent event) {
        effects++;
    }
}
