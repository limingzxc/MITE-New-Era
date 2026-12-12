package com.github.limingzxc.mitenewera.testing.client;

import java.io.IOException;
import java.nio.file.Paths;
import java.util.Collections;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;

import org.lwjgl.opengl.Display;

import com.github.limingzxc.mitenewera.MiteNewEra;
import com.github.limingzxc.mitenewera.diagnostics.A01MixinDiagnostics;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostRuleTestRunner;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.github.limingzxc.mitenewera.testing.HostTestReportWriter;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent.ClientTickEvent;
import cpw.mods.fml.common.gameevent.TickEvent.Phase;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Explicit smoke run: observe the real display/main menu, preserve evidence, then exit. */
@SideOnly(Side.CLIENT)
public final class ClientStartupSmoke {

    private static final int MAX_STARTUP_TICKS = 1200;
    private static boolean registered;
    private int elapsedTicks;
    private boolean finished;

    private ClientStartupSmoke() {}

    public static synchronized void registerIfEnabled() {
        if (!Boolean.getBoolean("mitenewera.runClientSmoke") || registered) return;
        FMLCommonHandler.instance()
            .bus()
            .register(new ClientStartupSmoke());
        registered = true;
    }

    @SubscribeEvent
    public void onClientTick(ClientTickEvent event) {
        if (finished || event.phase != Phase.END) return;
        elapsedTicks++;
        Minecraft minecraft = Minecraft.getMinecraft();
        boolean ready = Display.isCreated() && minecraft.theWorld == null
            && minecraft.currentScreen instanceof GuiMainMenu;
        if (!ready && elapsedTicks < MAX_STARTUP_TICKS) return;
        finished = true;
        HostRuleCheck startup = new HostRuleCheck() {

            @Override
            public String id() {
                return "A01-client-startup";
            }

            @Override
            public void verify(HostTestContext context) {
                if (!ready) {
                    throw new AssertionError(
                        "Client did not reach a created display and main menu without a world within "
                            + MAX_STARTUP_TICKS
                            + " ticks");
                }
                if (!A01MixinDiagnostics.observations()
                    .contains("client-startGame-head")) {
                    throw new AssertionError("Transformed client did not record client-startGame-head");
                }
                if (A01MixinDiagnostics.observations()
                    .contains("server-run-head")) {
                    throw new AssertionError("Main-menu smoke unexpectedly observed a server startup probe");
                }
            }
        };
        HostRuleTestRunner.Report report = HostRuleTestRunner.runChecks(Collections.singletonList(startup), null);
        try {
            HostTestReportWriter.write(
                Paths.get(System.getProperty("mitenewera.clientSmokeReport", "client-smoke-results.xml")),
                report);
            MiteNewEra.LOG.info("MNE client startup smoke: {}/{} passed", report.getPassed(), report.getTotal());
            if (report.getFailed() != 0) {
                MiteNewEra.LOG.error(
                    "Client startup assertion failed",
                    report.getResults()
                        .get(0)
                        .getFailure());
            }
        } catch (IOException failure) {
            throw new IllegalStateException("Could not preserve client-smoke evidence", failure);
        } finally {
            minecraft.shutdown();
        }
    }
}
