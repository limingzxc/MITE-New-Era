package com.github.limingzxc.mitenewera.testing.pair;

import java.io.IOException;
import java.nio.file.Files;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiDisconnected;
import net.minecraft.client.gui.GuiGameOver;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.entity.player.EntityPlayer;

import com.github.limingzxc.mitenewera.network.PlayerStateNetwork;
import com.github.limingzxc.mitenewera.network.SnapshotRequest;

import cpw.mods.fml.client.FMLClientHandler;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent.ClientTickEvent;
import cpw.mods.fml.common.gameevent.TickEvent.Phase;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Observe the local player, never seed client data. */
@SideOnly(Side.CLIENT)
public final class PairClient extends PairSession {

    private final boolean a = "A".equals(role);
    private boolean connecting;
    private EntityPlayer prior;
    private int ticks;
    private int deathTicks;
    private boolean probeSent;

    public static void registerIfEnabled() {
        String name = System.getProperty("mitenewera.pairTest");
        if (!"A".equals(name) && !"B".equals(name)) return;
        FMLCommonHandler.instance()
            .bus()
            .register(
                foodSession() ? new JumpSyncPairClient()
                    : a02Durability() ? new A02DurabilityPairClient()
                        : trialGrid() ? new TrialPairClient() : new PairClient());
    }

    @SubscribeEvent
    public void tick(ClientTickEvent event) {
        if (finished || event.phase != Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        try {
            advance(mc);
        } catch (Exception | AssertionError | LinkageError failure) {
            fail(failure);
            mc.shutdown();
        }
    }

    private void advance(Minecraft mc) throws IOException {
        EntityPlayer player = mc.thePlayer;
        if (++ticks > 1200 || mc.currentScreen instanceof GuiDisconnected) {
            throw new AssertionError(mc.currentScreen + " " + PairState.describe(player));
        }
        if (!connecting && mc.currentScreen instanceof GuiMainMenu) {
            if ((step == Step.RECONNECT || step == Step.RELOAD) && !observed("server", step)) return;
            connecting = true;
            FMLClientHandler handler = FMLClientHandler.instance();
            handler.setupServerList();
            handler.connectToServer(mc.currentScreen, new ServerData("pair", "127.0.0.1:" + port));
            return;
        }
        if (player == null || !observed("server", step)) return;
        boolean won = Files.isRegularFile(directory.resolve("winner-" + role));
        if (step == Step.DEATH && a) {
            if (!(mc.currentScreen instanceof GuiGameOver) || ++deathTicks < 22) return;
            prior = player;
            player.respawnPlayer();
            mc.displayGuiScreen(null);
            done(player, "Respawn requested");
            return;
        }
        if (player.dimension != (a && step == Step.NETHER ? -1 : 0) || !player.isEntityAlive()
            || !PairState.matches(player, a, life())) return;
        if (step.compareTo(Step.REPAIR) > 0 && !PairRepair.saved(player, a, won, step.compareTo(Step.RESPAWN) >= 0))
            return;
        switch (step) {
            case REPLAY_RETURN:
            case REPLAY_RESPAWN:
                String evidence = PairSnapshots.rejection(step == Step.REPLAY_RETURN ? 1 : 2, a);
                if (evidence == null) return;
                done(player, evidence);
                break;
            case HIGH:
                if (ticks < 40) return;
                String retry = a ? PairSnapshots.retryEvidence() : "";
                if (retry == null) return;
                done(player, "Full XP after S1F" + (a ? " retry-stop=" + retry : ""));
                break;
            case OPEN:
                if (!PairKilnClient.ready(mc)) return;
                done(player, "Shared output 4");
                break;
            case CLICK:
                PairKilnClient.click(mc);
                done(player, "Predicted 4");
                break;
            case KILN:
                if (!PairKilnClient.settled(mc, won)) return;
                done(player, "Corrected inventory " + (won ? 4 : 0));
                break;
            case CLAY:
                if (!PairKilnClient.load(mc, a, won)) return;
                done(
                    player,
                    a ? "Clay 4, fuel consumed, flame and progress active" : "Shift-loaded 4 clay + 1 charcoal");
                break;
            case BRICKS:
                if (!PairKilnClient.offered(mc, won)) return;
                done(player, "Shared output 4 bricks, inputs empty");
                break;
            case BRICK_TAKE:
                if (!PairKilnClient.take(mc, a, won)) return;
                done(player, a ? "Shift on empty output gave nothing" : "Shift took 4 bricks");
                break;
            case DROP:
            case RESTART:
            case RECOVER:
                int expected = step == Step.RECOVER ? 0 : 6;
                if (PairOrbs.total(player) != expected) return;
                String saved = step == Step.RESTART
                    ? " copper pickaxe " + (a ? "absent, no bricks" : "damage 2000, 4 bricks")
                    : "";
                done(player, "Visible orb XP " + expected + saved);
                break;
            case LOGOUT:
            case LEAVE:
                if (step == Step.LEAVE) {
                    if (!probeSent) {
                        mc.thePlayer.closeScreen();
                        if (a) {
                            PlayerStateNetwork.channel()
                                .sendToServer(new SnapshotRequest(PairSnapshots.currentGeneration()));
                            probeSent = true;
                        }
                    }
                    if (a && !Files.isRegularFile(directory.resolve(QueuedSnapshotPair.HELD))) return;
                }
                if (a) {
                    prior = player;
                    disconnect(mc);
                    connecting = false;
                }
                done(player, a ? "Disconnected" : "Online");
                break;
            case RECONNECT:
                if (player == prior || !PairKiln.inventory(player, won, !a) || !PairRepair.placed(player.worldObj))
                    return;
                done(player, "Inventory after reconnect " + (won ? 4 : 0) + " ingots, " + (a ? 0 : 4) + " bricks");
                break;
            case BENCH:
            case PREVIEW:
            case WORK:
            case REPAIR:
                if (!PairRepairClient.observe(mc, step, a, won)) return;
                done(player, a ? "Private grid empty" : PairRepairClient.detail(step));
                break;
            case RELOAD:
            case RESPAWN:
                if (player == prior) return;
                done(player, a ? "New player" : "Still online");
                break;
            case EXIT:
                record(PairState.describe(player));
                finished = true;
                disconnect(mc);
                mc.shutdown();
                break;
            default:
                done(player, "Synchronized");
        }
    }

    private void done(EntityPlayer player, String detail) throws IOException {
        if (step == Step.LOGIN || step == Step.RECONNECT
            || step == Step.NETHER
            || step == Step.RETURN
            || step == Step.RESPAWN
            || step == Step.RELOAD
            || step == Step.RESTART) {
            detail += " " + PairSnapshots.threadEvidence();
        }
        record(detail + " " + PairState.describe(player));
        step = step == Step.DROP ? Step.LOGOUT : Step.values()[step.ordinal() + 1];
        ticks = 0;
    }

    private static void disconnect(Minecraft mc) {
        mc.theWorld.sendQuittingDisconnectingPacket();
        mc.loadWorld(null);
        mc.displayGuiScreen(new GuiMainMenu());
    }
}
