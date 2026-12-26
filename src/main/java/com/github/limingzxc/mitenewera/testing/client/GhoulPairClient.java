package com.github.limingzxc.mitenewera.testing.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiDisconnected;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ScreenShotHelper;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.common.MinecraftForge;

import com.github.limingzxc.mitenewera.client.entity.GhoulRenderer;
import com.github.limingzxc.mitenewera.combat.GhoulPair;
import com.github.limingzxc.mitenewera.entity.Ghoul;

import cpw.mods.fml.client.FMLClientHandler;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent.ClientTickEvent;
import cpw.mods.fml.common.gameevent.TickEvent.Phase;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public final class GhoulPairClient extends GhoulPair {

    private boolean connecting;
    private boolean reconnecting;
    private int frames;
    private Ghoul rendered;

    public static void registerIfEnabled() {
        String name = System.getProperty("mitenewera.ghoulRole");
        if (!"A".equals(name) && !"B".equals(name)) return;
        GhoulPairClient client = new GhoulPairClient();
        MinecraftForge.EVENT_BUS.register(client);
        FMLCommonHandler.instance()
            .bus()
            .register(client);
    }

    @SubscribeEvent
    public void rendered(RenderLivingEvent.Post event) {
        if (event.entity instanceof Ghoul && event.renderer instanceof GhoulRenderer && !event.entity.isInvisible()) {
            rendered = (Ghoul) event.entity;
            frames++;
        }
    }

    @SubscribeEvent
    public void tick(ClientTickEvent event) {
        if (done || event.phase != Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        try {
            observe(mc);
        } catch (Exception | AssertionError | LinkageError failure) {
            fail(failure);
            mc.shutdown();
        }
    }

    private void observe(Minecraft mc) throws IOException {
        if (++ticks > 3000 || mc.currentScreen instanceof GuiDisconnected) {
            throw new AssertionError("Lost ghoul session, frames=" + frames + ", screen=" + mc.currentScreen);
        }
        if (!connecting && mc.currentScreen instanceof GuiMainMenu) {
            if (reconnecting && !seen("server", "offline")) return;
            connecting = true;
            FMLClientHandler.instance()
                .setupServerList();
            FMLClientHandler.instance()
                .connectToServer(mc.currentScreen, new ServerData("ghoul", "127.0.0.1:" + port));
            return;
        }
        EntityPlayer player = mc.thePlayer;
        if (player == null || !seen("server", "ready")) return;
        PotionEffect slow = player.getActivePotionEffect(Potion.moveSlowdown);
        if ("B".equals(role) && (slow != null || player.getHealth() != 6)) throw new AssertionError("B affected");
        if (round == 1 && "A".equals(role) && slow != null && player.getHealth() == 1) {
            if (slow.getAmplifier() != 5 || slow.getDuration() > 50 || slow.getDuration() <= 0)
                throw new AssertionError("Incorrect slowness " + slow);
            if (!reconnecting) {
                record("slow", "amplifier=5 ticks=" + slow.getDuration());
                record("leave", "hp=1");
                reconnecting = true;
                connecting = false;
                frames = 0;
                rendered = null;
                disconnect(mc);
                return;
            }
            if (!seen(role, "resumed")) record("resumed", "hp=1 amplifier=5 ticks=" + slow.getDuration());
        }
        String observation = reconnecting ? "renderedAgain" : "visible";
        if (!seen(role, observation)) {
            if (frames < 15 || mc.currentScreen != null
                || rendered.getHealth() != 13
                || !player.canEntityBeSeen(rendered)
                || !mc.theWorld.loadedEntityList.contains(rendered)) return;
            if (round == 2 && "A".equals(role) && (player.getHealth() != 1 || slow != null))
                throw new AssertionError("A state changed after restart");
            String file = round + "-" + role + "-" + observation + ".png";
            ScreenShotHelper.saveScreenshot(dir.toFile(), file, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
            Path image = dir.resolve("screenshots")
                .resolve(file);
            if (!Files.isRegularFile(image)) throw new AssertionError("Missing ghoul screenshot");
            Files.copy(image, dir.resolve(file));
            record(observation, "entity=" + rendered.getEntityId() + " hp=13 frames=" + frames);
        }
        if (round == 1 && seen("server", "expired")
            && !seen(role, "expired")
            && slow == null
            && ("B".equals(role) || player.getHealth() == 1 && seen(role, "resumed"))) {
            record("expired", "hp=" + player.getHealth() + " slow absent");
        }
        if (seen("server", "exit")) {
            if (slow != null) throw new AssertionError("Unexpected slow on exit");
            record("logout", "hp=" + player.getHealth());
            done = true;
            disconnect(mc);
            mc.shutdown();
        }
    }

    private static void disconnect(Minecraft mc) {
        mc.theWorld.sendQuittingDisconnectingPacket();
        mc.loadWorld(null);
        // A render may still run after ClientTickEvent.END, including when shutdown was requested.
        mc.displayGuiScreen(new GuiMainMenu());
    }
}
