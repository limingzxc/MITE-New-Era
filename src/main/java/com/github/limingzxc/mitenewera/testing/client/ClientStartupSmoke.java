package com.github.limingzxc.mitenewera.testing.client;

import java.io.IOException;
import java.nio.file.Paths;
import java.util.Collections;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.util.StatCollector;

import org.lwjgl.opengl.Display;

import com.github.limingzxc.mitenewera.MiteNewEra;
import com.github.limingzxc.mitenewera.content.R196ContentItems;
import com.github.limingzxc.mitenewera.diagnostics.A01MixinDiagnostics;
import com.github.limingzxc.mitenewera.harvest.drop.GravelHarvestClientCheck;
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
                verifyMaterialPresentation(R196ContentItems.copperIngot());
                verifyMaterialPresentation(R196ContentItems.copperNugget());
                for (String name : new String[] { "silver_nugget", "mithril_nugget", "adamantium_nugget",
                    "flint_fragment", "obsidian_fragment", "emerald_shard", "diamond_shard", "quartz_shard" }) {
                    verifyMaterialPresentation(R196ContentItems.requireItem(name));
                }
                FurnaceOutputPickupClientCheck.verify();
                PlayerEnergyMovementClientCheck.verify();
                GravelHarvestClientCheck.verify();
                CowHideClientCheck.verify();
                if (Items.flint.getItemStackLimit() != 16 || !Item.getItemFromBlock(Blocks.gravel)
                    .getHasSubtypes()
                    || Item.getItemFromBlock(Blocks.gravel)
                        .getMetadata(1) != 0
                    || Item.getItemFromBlock(Blocks.gravel)
                        .getMetadata(2) != 2
                    || Blocks.gravel.damageDropped(1) != 0
                    || Blocks.gravel.damageDropped(2) != 2) {
                    throw new AssertionError("C01-05 client gravel metadata/flint stack contract differs");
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

    private static void verifyMaterialPresentation(Item item) {
        if (item.getCreativeTab() != CreativeTabs.tabMaterials) {
            throw new AssertionError("Material missing from the creative materials tab: " + item.getUnlocalizedName());
        }
        String key = item.getUnlocalizedName() + ".name";
        if (key.equals(StatCollector.translateToLocal(key))) {
            throw new AssertionError("Material name is missing: " + key);
        }
        if (item.getIconFromDamage(0) == null) {
            throw new AssertionError("Material icon was not loaded: " + item.getUnlocalizedName());
        }
    }
}
