package com.github.limingzxc.mitenewera.testing.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.network.NetworkManager;
import net.minecraft.profiler.Profiler;
import net.minecraft.util.DamageSource;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.WorldEvent;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public final class CowHideClientCheck {

    private CowHideClientCheck() {}

    public static void verify() {
        NetHandlerPlayClient handler = new NetHandlerPlayClient(
            Minecraft.getMinecraft(),
            null,
            new NetworkManager(true));
        WorldClient world = new WorldClient(
            handler,
            new WorldSettings(0L, WorldSettings.GameType.SURVIVAL, false, false, WorldType.DEFAULT),
            0,
            EnumDifficulty.NORMAL,
            new Profiler());
        try {
            EntityCow cow = new EntityCow(world);
            cow.captureDrops = true;
            cow.onDeath(DamageSource.generic);
            if (!cow.capturedDrops.isEmpty() || !world.loadedEntityList.isEmpty()) {
                throw new AssertionError("Client committed cow drops");
            }
        } finally {
            MinecraftForge.EVENT_BUS.post(new WorldEvent.Unload(world));
            handler.cleanup();
        }
    }
}
