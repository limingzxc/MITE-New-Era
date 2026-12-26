package com.github.limingzxc.mitenewera.testing.pair;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiDisconnected;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.inventory.GuiChest;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.server.S32PacketConfirmTransaction;

import cpw.mods.fml.client.FMLClientHandler;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent.ClientTickEvent;
import cpw.mods.fml.common.gameevent.TickEvent.Phase;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** A performs ordinary GUI clicks; B observes the same live server session. */
@SideOnly(Side.CLIENT)
public final class A02DurabilityPairClient extends PairSession {

    private final boolean a = "A".equals(role);
    private final A02ChestSync chestSync = new A02ChestSync();
    private boolean connecting;
    private EntityPlayer previous;
    private int ticks;
    private int index;
    private int phase;
    private int expectedConfirmationCount;
    private short lastAction;
    private boolean hasLastAction;

    public A02DurabilityPairClient() {
        if (!a02Durability() || (round != 1 && round != 2) || (!a && !"B".equals(role))) {
            throw new IllegalStateException("Expected an A02 durability pair client");
        }
    }

    public static void registerIfEnabled() {
        String name = System.getProperty("mitenewera.pairTest");
        if (!"A".equals(name) && !"B".equals(name)) return;
        FMLCommonHandler.instance()
            .bus()
            .register(new A02DurabilityPairClient());
    }

    public static void recordConfirmation(S32PacketConfirmTransaction packet) {
        if (!"A".equals(System.getProperty("mitenewera.pairTest"))) return;
        Path path = Paths.get(System.getProperty("mitenewera.pairDir"), "A02-confirmations.txt");
        String line = packet.func_148889_c() + "," + packet.func_148890_d() + "," + packet.func_148888_e() + "\n";
        try {
            Files.write(
                path,
                line.getBytes(StandardCharsets.US_ASCII),
                StandardOpenOption.CREATE,
                StandardOpenOption.APPEND);
        } catch (IOException error) {
            throw new IllegalStateException("Could not record the live A02 S32 confirmation", error);
        }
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
        if (++ticks > 3600 || mc.currentScreen instanceof GuiDisconnected) {
            throw new AssertionError(mc.currentScreen + " " + PairState.describe(player));
        }
        if (!connecting && mc.currentScreen instanceof GuiMainMenu) {
            if (step == Step.RECONNECT && !observed("server", Step.RECONNECT)) return;
            // Start the second local handshake only after A has joined this round.
            if (!a && !observed("server", Step.LOGIN)) return;
            connecting = true;
            FMLClientHandler handler = FMLClientHandler.instance();
            handler.setupServerList();
            handler.connectToServer(mc.currentScreen, new ServerData("A02 pair", "127.0.0.1:" + port));
            return;
        }
        if (player == null) return;
        if (round == 2) {
            advanceRestart(mc, player);
            return;
        }
        if (!a) {
            A02DurabilityPair.requireNoSamples(player, "Observer client B");
            if (!observed("server", Step.EXIT)) return;
            leave(mc, player);
            return;
        }
        if (observed("server", Step.EXIT)) {
            if (player.openContainer != player.inventoryContainer) return;
            if (!A02DurabilityPair.hasSamples(player, 3)) return;
            leave(mc, player);
            return;
        }
        if (index >= A02DurabilityPair.DAMAGES.length) return;
        if (!marker("server", Step.OPEN, index).toFile()
            .isFile()) return;
        if (!(mc.currentScreen instanceof GuiChest) || !(player.openContainer instanceof ContainerChest)) return;

        if (phase == 0) {
            // OPEN records server progress independently of the S30/S2F slot update.
            ContainerChest chest = (ContainerChest) player.openContainer;
            ItemStack visible = chest.getSlot(0)
                .getStack();
            for (int slot = 1; slot < chest.getLowerChestInventory()
                .getSizeInventory(); slot++) {
                if (chest.getSlot(slot)
                    .getStack() != null) {
                    throw new AssertionError("Extra A02 chest stack in slot " + slot);
                }
            }
            boolean extra = player.inventory.getItemStack() != null
                || A02DurabilityPair.findPlayerStack(player, index) != null;
            if (!chestSync.ready(index, visible == null, sample -> A02DurabilityPair.matches(visible, sample), extra))
                return;
            int before = confirmationCount();
            ItemStack returned = mc.playerController.windowClick(player.openContainer.windowId, 0, 0, 1, player);
            if (!A02DurabilityPair.matches(returned, index)) {
                throw new AssertionError("Client shift-click returned a changed chest stack " + index);
            }
            expectedConfirmationCount = before + 1;
            phase = 1;
            return;
        }
        if (phase == 1) {
            if (!confirm(expectedConfirmationCount, player.openContainer.windowId)) return;
            if (A02DurabilityPair.findPlayerStack(player, index) == null || player.openContainer.getSlot(0)
                .getStack() != null) {
                throw new AssertionError("Accepted client click did not update the local inventory " + index);
            }
            mark("A", Step.HIGH, index, "accepted S32, chest to inventory");
            phase = 2;
            return;
        }
        if (phase == 2) {
            if (!marker("server", Step.RETURN, index).toFile()
                .isFile()) return;
            int slot = A02DurabilityPair.findPlayerContainerSlot(player, index);
            if (slot < 0) throw new AssertionError("Could not find the sample in a live player container slot");
            int before = confirmationCount();
            ItemStack returned = mc.playerController.windowClick(player.openContainer.windowId, slot, 0, 1, player);
            if (!A02DurabilityPair.matches(returned, index)) {
                throw new AssertionError("Client shift-click returned a changed player stack " + index);
            }
            expectedConfirmationCount = before + 1;
            phase = 3;
            return;
        }
        if (phase == 3) {
            if (!confirm(expectedConfirmationCount, player.openContainer.windowId)) return;
            if (!A02DurabilityPair.matches(
                player.openContainer.getSlot(0)
                    .getStack(),
                index) || A02DurabilityPair.findPlayerStack(player, index) != null) {
                throw new AssertionError("Accepted client click did not update the local chest " + index);
            }
            mark("A", Step.RETURN, index, "accepted S32, inventory to chest");
            index++;
            phase = 0;
        }
    }

    private void advanceRestart(Minecraft mc, EntityPlayer player) throws IOException {
        if (observed("server", Step.EXIT)) {
            if (player.openContainer != player.inventoryContainer) return;
            if (step != Step.EXIT) throw new AssertionError("Premature restart exit");
            if (a) A02DurabilityPair.requireSamples(player, 1, 3);
            else A02DurabilityPair.requireNoSamples(player, "Observer at exit");
            leave(mc, player);
            return;
        }
        if (step == Step.RESTART) {
            if (!observed("server", Step.RESTART)) return;
            if (a) {
                if (!A02DurabilityPair.hasSamples(player, 3)) return;
                record("Persisted player inventory loaded damage=268800 aux=7");
            } else {
                A02DurabilityPair.requireNoSamples(player, "Observer client B after restart");
                record("Observer inventory remained empty after restart");
            }
            step = Step.HIGH;
            ticks = 0;
            return;
        }
        if (step == Step.HIGH) {
            if (!observed("server", Step.HIGH)) return;
            if (a) {
                if (!A02DurabilityPair.hasSamples(player, 3)) return;
                record("Persisted damage=268800 remains exact before pickup");
            } else {
                if (!A02DurabilityPair.hasSamples(player, 1)) return;
                record("Picked up the actual damage=32768 entity item");
            }
            step = Step.RETURN;
            ticks = 0;
            return;
        }
        if (step == Step.RETURN) {
            if (!observed("server", Step.RETURN)) return;
            if (a) {
                if (!A02DurabilityPair.hasSamples(player, 1, 3)) return;
                record("Picked up B's actually dropped damage=32768 item; persisted sample retained");
            } else {
                if (!A02DurabilityPair.hasSamples(player)) return;
                record("Dropped sample through the normal player toss path");
            }
            step = Step.DROP;
            ticks = 0;
            return;
        }
        if (step == Step.DROP) {
            if (!observed("server", Step.DROP)) return;
            if (a) A02DurabilityPair.requireSamples(player, 1, 3);
            if (!a) A02DurabilityPair.requireNoSamples(player, "Observer client B after final pickup");
            record("Server confirmed player and entity state after drop and pickup");
            previous = player;
            step = Step.RECONNECT;
            if (a) {
                disconnect(mc);
                connecting = false;
            }
            return;
        }
        if (step == Step.RECONNECT && observed("server", Step.RECONNECT)) {
            if (a) {
                if (player == previous || !A02DurabilityPair.hasSamples(player, 1, 3)) return;
                record("Rejoined with both samples after a separate logout");
            } else {
                if (player != previous) throw new AssertionError("B unexpectedly reconnected");
                A02DurabilityPair.requireNoSamples(player, "B while A reconnects");
                record("B remained online without receiving a sample");
            }
            step = Step.EXIT;
        }
    }

    private boolean confirm(int requiredCount, int windowId) throws IOException {
        List<String> lines = confirmations();
        if (lines.size() < requiredCount) return false;
        if (lines.size() != requiredCount) throw new AssertionError("Unexpected extra S32 transaction " + lines);
        String[] fields = lines.get(requiredCount - 1)
            .split(",", -1);
        if (fields.length != 3 || Integer.parseInt(fields[0]) != windowId || !"true".equals(fields[2])) {
            throw new AssertionError(
                "Expected accepted S32 for the actual chest click: " + lines.get(requiredCount - 1));
        }
        short action = Short.parseShort(fields[1]);
        if (hasLastAction && action != (short) (lastAction + 1)) {
            throw new AssertionError("S32 action sequence skipped or repeated: " + lastAction + " -> " + action);
        }
        lastAction = action;
        hasLastAction = true;
        return true;
    }

    private int confirmationCount() throws IOException {
        return confirmations().size();
    }

    private List<String> confirmations() throws IOException {
        Path path = directory.resolve("A02-confirmations.txt");
        return Files.exists(path) ? Files.readAllLines(path, StandardCharsets.US_ASCII)
            : java.util.Collections.<String>emptyList();
    }

    private void leave(Minecraft mc, EntityPlayer player) throws IOException {
        Files.write(
            super.marker(role, Step.EXIT),
            ("A02 live transaction scenario complete " + PairState.describe(player)).getBytes(StandardCharsets.UTF_8),
            StandardOpenOption.CREATE_NEW);
        finished = true;
        disconnect(mc);
        mc.shutdown();
    }

    private static void disconnect(Minecraft mc) {
        mc.theWorld.sendQuittingDisconnectingPacket();
        mc.loadWorld(null);
        mc.displayGuiScreen(new GuiMainMenu());
    }

    private Path marker(String actor, Step stage, int item) {
        return A02DurabilityPair.marker(directory, round, actor, stage, item);
    }

    private void mark(String actor, Step stage, int item, String detail) throws IOException {
        Files.write(marker(actor, stage, item), detail.getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE_NEW);
    }
}
