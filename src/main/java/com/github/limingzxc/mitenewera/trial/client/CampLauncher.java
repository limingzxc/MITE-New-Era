package com.github.limingzxc.mitenewera.trial.client;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.LinkOption;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraft.world.storage.WorldInfo;
import net.minecraftforge.common.MinecraftForge;

import com.github.limingzxc.mitenewera.trial.TrialCamp;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent.ClientTickEvent;
import cpw.mods.fml.common.gameevent.TickEvent.Phase;

/** Launch once. Exiting the world returns the player to the ordinary menu. */
public final class CampLauncher {

    private boolean launched;

    public static void registerIfEnabled() {
        if (!Boolean.getBoolean("mitenewera.copperCamp")) return;
        FMLCommonHandler.instance()
            .bus()
            .register(new CampLauncher());
        if (System.getProperty("mitenewera.campSmokeReport") != null) {
            CampRoundTrip driver = new CampRoundTrip();
            FMLCommonHandler.instance()
                .bus()
                .register(driver);
            MinecraftForge.EVENT_BUS.register(driver);
        }
    }

    @SubscribeEvent
    public void start(ClientTickEvent event) {
        if (launched || event.phase != Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld != null || !(mc.currentScreen instanceof GuiMainMenu)) return;
        launched = true;
        String folder = TrialCamp.FOLDER;
        if (!folder.matches("CopperCamp|Smoke-[a-f0-9-]{36}")) throw new IllegalArgumentException("Invalid camp name");
        File saves = new File(mc.mcDataDir, "saves");
        File target = new File(saves, folder);
        boolean exists = Files.exists(target.toPath(), LinkOption.NOFOLLOW_LINKS);
        if (Files.isSymbolicLink(saves.toPath()) || Files.isSymbolicLink(target.toPath())
            || exists && System.getProperty("mitenewera.campSmokeReport") != null) {
            throw new IllegalStateException("Refusing to reuse linked or non-isolated test world");
        }
        WorldSettings settings = null;
        if (!exists) {
            settings = new WorldSettings(TrialCamp.SEED, WorldSettings.GameType.SURVIVAL, false, false, WorldType.FLAT);
            TrialCamp.armNewSave();
        } else {
            WorldInfo info = mc.getSaveLoader()
                .getWorldInfo(folder);
            if (info == null || info.getSeed() != TrialCamp.SEED || info.getTerrainType() != WorldType.FLAT) {
                throw new IllegalStateException("Unexpected or unreadable camp save. No world was generated.");
            }
        }
        mc.gameSettings.difficulty = EnumDifficulty.HARD;
        mc.launchIntegratedServer(folder, "Copper Camp", settings);
    }
}
