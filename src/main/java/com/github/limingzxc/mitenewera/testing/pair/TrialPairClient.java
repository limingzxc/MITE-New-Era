package com.github.limingzxc.mitenewera.testing.pair;

import java.io.IOException;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiDisconnected;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.entity.player.EntityPlayer;

import com.github.limingzxc.mitenewera.client.crafting.TrialWorkbenchGui;
import com.github.limingzxc.mitenewera.crafting.trial.TrialContainer;

import cpw.mods.fml.client.FMLClientHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent.ClientTickEvent;
import cpw.mods.fml.common.gameevent.TickEvent.Phase;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Both players use the window protocol. Only A cancels a running order. */
@SideOnly(Side.CLIENT)
public final class TrialPairClient extends PairSession {

    private final boolean a = "A".equals(role);
    private boolean connecting;
    private EntityPlayer disconnected;
    private boolean clicked;
    private int elapsed;
    private int returnSlot;
    private int ticks;

    TrialPairClient() {
        if (!trialGrid() || (!a && !"B".equals(role))) throw new IllegalStateException("Invalid trial client");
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
            String detail = player == null ? ""
                : " window=" + player.openContainer.windowId
                    + " slots="
                    + player.openContainer.getInventory()
                    + " cursor="
                    + player.inventory.getItemStack();
            throw new AssertionError("Trial " + step + " clicked=" + clicked + " screen=" + mc.currentScreen + detail);
        }
        if (!connecting && mc.currentScreen instanceof GuiMainMenu) {
            if (step == Step.WOOD_REJOIN && !observed("server", step)) return;
            connecting = true;
            FMLClientHandler handler = FMLClientHandler.instance();
            handler.setupServerList();
            handler.connectToServer(mc.currentScreen, new ServerData("pair", "127.0.0.1:" + port));
            return;
        }
        if (player == null || !observed("server", step)) return;
        TrialContainer table = TrialPair.table(player);
        if (table != null && !(mc.currentScreen instanceof TrialWorkbenchGui)) return;
        switch (step) {
            case LOGIN:
                if (!player.onGround || !TrialPair.station(player.worldObj) || !TrialPair.supplied(player)) return;
                done("Four fragments at the same hand station", Step.TRIAL_OPEN);
                break;
            case TRIAL_OPEN:
                if (!TrialPair.empty(player) || !TrialPair.supplied(player)) return;
                done("Empty private window " + table.windowId, Step.TRIAL_GRID);
                break;
            case TRIAL_GRID:
                if (!clicked) {
                    int source = 10;
                    for (int slot : a ? TrialPair.LEFT : TrialPair.RIGHT) {
                        mc.playerController.windowClick(table.windowId, source++, 0, 0, player);
                        mc.playerController.windowClick(table.windowId, slot, 0, 0, player);
                    }
                    mc.playerController.windowClick(table.windowId, 0, 0, 1, player);
                    clicked = true;
                    return;
                }
                if (!TrialPair.order(player, a, false)) return;
                done((a ? "Upper left" : "Lower right") + ", Shift left preview intact, period=50", Step.TRIAL_RUN);
                break;
            case TRIAL_RUN:
                if (!clicked) {
                    mc.playerController.windowClick(table.windowId, 0, 0, 0, player);
                    clicked = true;
                    return;
                }
                if (!TrialPair.order(player, a, true)) return;
                elapsed = table.elapsed();
                done("Running elapsed=" + elapsed + ", no early output", Step.TRIAL_CANCEL);
                break;
            case TRIAL_CANCEL:
                if (a && !clicked) {
                    mc.playerController.windowClick(table.windowId, 0, 0, 0, player);
                    clicked = true;
                    return;
                }
                if (!TrialPair.order(player, a, !a) || (!a && (!observed("A", step) || table.elapsed() <= elapsed)))
                    return;
                done("After A canceled, elapsed=" + table.elapsed(), Step.TRIAL_FINISH);
                break;
            case TRIAL_FINISH:
                if (a ? !TrialPair.order(player, true, false)
                    : !TrialPair.empty(player) || !TrialPair.inventory(player, 0, true)) return;
                done(a ? "Four in grid, zero output" : "Empty grid and one flint", Step.TRIAL_RETRY);
                break;
            case TRIAL_RETRY:
                if (a && !clicked) {
                    if (!TrialPair.order(player, true, false)) return;
                    mc.playerController.windowClick(table.windowId, 0, 0, 0, player);
                    clicked = true;
                    return;
                }
                if (a ? !TrialPair.order(player, true, true)
                    : !TrialPair.empty(player) || !TrialPair.inventory(player, 0, true)) return;
                done(a ? "Restarted with four fragments at " + table.elapsed() + "/50" : "One flint", Step.TRIAL_CLOSE);
                break;
            case TRIAL_CLOSE:
                if (!a && !clicked) {
                    mc.thePlayer.closeScreen();
                    clicked = true;
                    return;
                }
                if (!(mc.currentScreen instanceof TrialWorkbenchGui) && TrialPair.settled(player, a))
                    done(a ? "Server closed window, picked up four fragments" : "Kept one flint", Step.LOG_SUPPLY);
                break;
            case LOG_SUPPLY:
                if (TrialPair.vanillaReady(player, a, false)) done("One log in slot 35", Step.LOG_GRID);
                break;
            case LOG_GRID:
            case PLANK_GRID:
                boolean sticks = step == Step.PLANK_GRID;
                if (!clicked) {
                    // Wait for the server's hotbar selection sent after its window-0 slot deltas.
                    if (sticks && player.inventory.currentItem != TrialPair.SYNC_SLOT) return;
                    if (!TrialPair.vanillaReady(player, a, sticks)) return;
                    returnSlot = sticks ? TrialPair.remainingSlot(player, a) : 35;
                    mc.playerController.windowClick(0, returnSlot, 0, 0, player);
                    mc.playerController.windowClick(0, 1, sticks ? 1 : 0, 0, player);
                    if (sticks) mc.playerController.windowClick(0, 3, 0, 0, player);
                    mc.playerController.windowClick(0, 0, 0, 1, player);
                    clicked = true;
                    return;
                }
                if (TrialPair.blocked(player, a, sticks)) done(
                    "Empty native result after Shift, hotbar=" + player.inventory.currentItem,
                    sticks ? Step.PLANK_RETURN : Step.LOG_RETURN);
                break;
            case LOG_RETURN:
            case PLANK_RETURN:
                boolean pair = step == Step.PLANK_RETURN;
                if (!clicked) {
                    mc.playerController.windowClick(0, 1, 0, 0, player);
                    mc.playerController.windowClick(0, returnSlot, 0, 0, player);
                    if (pair) {
                        mc.playerController.windowClick(0, 3, 0, 0, player);
                        mc.playerController.windowClick(0, returnSlot, 0, 0, player);
                    }
                    clicked = true;
                    return;
                }
                if (TrialPair.vanillaReady(player, a, pair))
                    done("Recovered inputs", pair ? Step.EXIT : Step.WOOD_OPEN);
                break;
            case WOOD_OPEN:
                if (TrialPair.suppliedWood(player, a)) done(a ? "One spruce log" : "One birch log", Step.WOOD_GRID);
                break;
            case WOOD_GRID:
                if (!clicked) {
                    mc.playerController.windowClick(table.windowId, 36, 0, 0, player);
                    mc.playerController.windowClick(table.windowId, 5, 0, 0, player);
                    clicked = true;
                    return;
                }
                if (TrialPair.woodOrder(player, a, false))
                    done(a ? "Preview four spruce planks" : "Preview four birch planks", Step.WOOD_RUN);
                break;
            case WOOD_RUN:
                if (!clicked) {
                    mc.playerController.windowClick(table.windowId, 0, 0, 0, player);
                    clicked = true;
                    return;
                }
                if (TrialPair.woodOrder(player, a, true))
                    done("Log intact, elapsed=" + table.elapsed() + "/" + table.period(), Step.WOOD_LEAVE);
                break;
            case WOOD_LEAVE:
                if (!TrialPair.woodOrder(player, a, true)) throw new AssertionError("Order lost before disconnect");
                int at = table.elapsed();
                if (a) {
                    disconnected = player;
                    // Do not click cancel or send a close-window packet before leaving.
                    mc.theWorld.sendQuittingDisconnectingPacket();
                    mc.loadWorld(null);
                    mc.displayGuiScreen(new GuiMainMenu());
                    connecting = false;
                }
                done((a ? "Disconnected" : "Still making birch planks") + " at " + at + "/41", Step.WOOD_REJOIN);
                break;
            case WOOD_REJOIN:
                if (a ? player == disconnected || !TrialPair.settled(player, true) || !player.onGround
                    : !TrialPair.carryingSpruce(player)) return;
                done(
                    a ? "Fresh player with four fragments only" : "One spruce log plus four birch planks",
                    Step.WOOD_HANDOFF);
                break;
            case WOOD_HANDOFF:
                if (!a && !clicked) {
                    if (!TrialPair.carryingSpruce(player)) return;
                    mc.playerController.windowClick(table.windowId, TrialPair.spruceSlot(player), 1, 4, player);
                    clicked = true;
                    return;
                }
                if (a ? !TrialPair.recoveredSpruce(player, false) : !TrialPair.woodDone(player, false)) return;
                done(a ? "Recovered the single log" : "Dropped the log, retained four birch planks", Step.WOOD_REOPEN);
                break;
            case WOOD_REOPEN:
                if (a && !clicked) {
                    if (!TrialPair.recoveredSpruce(player, true)) return;
                    mc.playerController.windowClick(table.windowId, TrialPair.spruceSlot(player), 0, 0, player);
                    mc.playerController.windowClick(table.windowId, 5, 0, 0, player);
                    clicked = true;
                    return;
                }
                if (a ? !TrialPair.woodOrder(player, true, false) : !TrialPair.woodDone(player, false)) return;
                done(a ? "New preview at 0/41" : "No second output", Step.WOOD_RETRY);
                break;
            case WOOD_RETRY:
                if (a && !clicked) {
                    mc.playerController.windowClick(table.windowId, 0, 0, 0, player);
                    clicked = true;
                    return;
                }
                if (a ? !TrialPair.woodOrder(player, true, true) : !TrialPair.woodDone(player, false)) return;
                done(a ? "Fresh order at " + table.elapsed() + "/41" : "Same four planks", Step.WOOD_FINISH);
                break;
            case WOOD_FINISH:
                if (TrialPair.woodDone(player, a)) done(
                    a ? "Four spruce planks and four fragments" : "Four birch planks and one flint",
                    Step.STICK_GRID);
                break;
            case STICK_GRID:
                if (!clicked) {
                    int source = TrialPair.plankSlot(player, a);
                    mc.playerController.windowClick(table.windowId, source, 0, 0, player);
                    mc.playerController.windowClick(table.windowId, 5, 1, 0, player);
                    mc.playerController.windowClick(table.windowId, 8, 1, 0, player);
                    mc.playerController.windowClick(table.windowId, source, 0, 0, player);
                    clicked = true;
                    return;
                }
                if (TrialPair.stickOrder(player, a, false)) done("Two planks in column, two left", Step.STICK_RUN);
                break;
            case STICK_RUN:
                if (!clicked) {
                    mc.playerController.windowClick(table.windowId, 0, 0, 0, player);
                    clicked = true;
                    return;
                }
                if (TrialPair.stickOrder(player, a, true)) done("Making sticks, both inputs intact", Step.STICK_FINISH);
                break;
            case STICK_FINISH:
                if (TrialPair.sticksDone(player, a, false)) done("Four sticks and two planks", Step.WOOD_CLOSE);
                break;
            case WOOD_CLOSE:
                if (!clicked) {
                    if (player.inventory.currentItem == TrialPair.SYNC_SLOT)
                        throw new AssertionError("Hotbar selection arrived before close");
                    mc.thePlayer.closeScreen();
                    clicked = true;
                    return;
                }
                if (TrialPair.sticksDone(player, a, true)) done("Both products retained", Step.PLANK_GRID);
                break;
            case RESTART:
                if (TrialPair.sticksDone(player, a, true)) done(
                    a ? "Reloaded four fragments, four sticks and two spruce planks"
                        : "Reloaded one flint, four sticks and two birch planks",
                    Step.EXIT);
                break;
            case EXIT:
                if (!TrialPair.sticksDone(player, a, true)) throw new AssertionError("Final inventory changed");
                record("Final inventory stable");
                finished = true;
                mc.theWorld.sendQuittingDisconnectingPacket();
                mc.loadWorld(null);
                mc.displayGuiScreen(new GuiMainMenu());
                mc.shutdown();
                break;
            default:
                throw new AssertionError(step);
        }
    }

    private void done(String detail, Step next) throws IOException {
        record(detail);
        step = next;
        clicked = false;
        ticks = 0;
    }
}
