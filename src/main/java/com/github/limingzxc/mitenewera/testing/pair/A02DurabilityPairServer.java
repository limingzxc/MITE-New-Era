package com.github.limingzxc.mitenewera.testing.pair;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Collections;
import java.util.List;

import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ServerConfigurationManager;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.world.World;

import com.github.limingzxc.mitenewera.item.HighDurabilityTestItems;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostRuleTestRunner;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.github.limingzxc.mitenewera.testing.HostTestReportWriter;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent.Phase;
import cpw.mods.fml.common.gameevent.TickEvent.ServerTickEvent;

/** Drives a live S2F/S30 to client C0E and accepted server S32 container transaction. */
public final class A02DurabilityPairServer extends PairSession {

    private static final int FLOOR = 64;
    private final MinecraftServer server = MinecraftServer.getServer();
    private final ServerConfigurationManager players = server.getConfigurationManager();
    private EntityPlayerMP playerA;
    private EntityPlayerMP playerB;
    private TileEntityChest chest;
    private ItemStack savedSample;
    private EntityItem drop;
    private int ticks;
    private int index;
    private int phase;

    public A02DurabilityPairServer() {
        if (!a02Durability() || (round != 1 && round != 2)
            || !"server".equals(role)
            || !server.isDedicatedServer()
            || !"pair-world".equals(server.getFolderName())
            || !"127.0.0.1".equals(server.getHostname())
            || server.getPort() != port) {
            throw new IllegalStateException("Expected a fresh loopback A02 durability test server");
        }
    }

    @SubscribeEvent
    public void tick(ServerTickEvent event) {
        if (finished || event.phase != Phase.END) return;
        try {
            advance(players.func_152612_a("MNEA"), players.func_152612_a("MNEB"));
        } catch (Exception | AssertionError | LinkageError failure) {
            fail(failure);
            server.initiateShutdown();
        }
    }

    private void advance(EntityPlayerMP a, EntityPlayerMP b) throws Exception {
        if (++ticks > 3600) throw new AssertionError("A02 pair timed out at " + step + " phase " + phase);
        if (step == Step.EXIT) {
            if (players.getCurrentPlayerCount() == 0 && observed("A", Step.EXIT) && observed("B", Step.EXIT)) finish();
            return;
        }
        if (a != null && !observed("server", Step.LOGIN)) {
            Files.write(marker("server", Step.LOGIN), new byte[0], StandardOpenOption.CREATE_NEW);
        }
        if (round == 2 && step == Step.DROP && a == null && observed("A", Step.DROP)) {
            require(b == playerB && b.isEntityAlive(), "B must remain online while A reconnects");
            A02DurabilityPair.requireSamples(b);
            step = Step.RECONNECT;
            record("A logged out, B is still present");
            return;
        }
        if (a == null || b == null) return;
        if (round == 2) {
            advanceRestart(a, b);
            return;
        }
        A02DurabilityPair.requireNoSamples(b, "Observer server player B");
        if (playerA == null) {
            setup(a, b);
            playerA = a;
            playerB = b;
            openSample(0, true);
            phase = 1;
            return;
        }
        if (a != playerA || b != playerB) throw new AssertionError("A02 clients unexpectedly reconnected");

        if (phase == 1 && observed("A", Step.HIGH, index)) {
            verifyConfirmations(2 * index + 1);
            require(A02DurabilityPair.findPlayerStack(a, index) != null, "Server did not receive the clicked sample");
            require(chest.getStackInSlot(0) == null, "Chest still contains the clicked sample");
            writeMarker("server", Step.RETURN, index, "Server observed exact C0E result");
            phase = 2;
            return;
        }
        if (phase == 2 && observed("A", Step.RETURN, index)) {
            verifyConfirmations(2 * index + 2);
            require(A02DurabilityPair.matches(chest.getStackInSlot(0), index), "Return click changed the chest sample");
            require(A02DurabilityPair.findPlayerStack(a, index) == null, "Return click duplicated the player sample");
            if (index == 1) savedSample = chest.decrStackSize(0, 1);
            if (++index < A02DurabilityPair.DAMAGES.length) {
                openSample(index, false);
                phase = 1;
            } else {
                a.closeScreen();
                ItemStack last = chest.decrStackSize(0, 1);
                require(A02DurabilityPair.matches(last, 3), "Missing final returned sample");
                require(a.inventory.addItemStackToInventory(last), "No room in A's inventory");
                a.inventory.markDirty();
                a.sendContainerToPlayer(a.inventoryContainer);
                chest.setInventorySlotContents(0, savedSample);
                savedSample = null;
                chest.markDirty();
                verifySaved(a, b);
                step = Step.EXIT;
                record("Eight accepted S32 responses. Saving A's 268800 and the chest's 32768");
            }
        }
    }

    private void verifySaved(EntityPlayerMP a, EntityPlayerMP b) {
        A02DurabilityPair.requireSamples(a, 3);
        A02DurabilityPair.requireSamples(b);
        require(chest != null && A02DurabilityPair.matches(chest.getStackInSlot(0), 1), "Missing persisted 32768");
        for (int i = 1; i < chest.getSizeInventory(); i++) {
            require(chest.getStackInSlot(i) == null, "Extra stack in the saved chest");
        }
        requireNoDrops(a.worldObj);
    }

    private void advanceRestart(EntityPlayerMP a, EntityPlayerMP b) throws IOException {
        if (playerA == null) {
            require(a.dimension == 0 && a.worldObj == b.worldObj, "Expected both players back in the overworld");
            playerA = a;
            playerB = b;
            chest = (TileEntityChest) a.worldObj.getTileEntity(8, FLOOR, 8);
            verifySaved(a, b);
            a.playerNetServerHandler.setPlayerLocation(6.5, FLOOR, 8.5, 0, 0);
            b.playerNetServerHandler.setPlayerLocation(10.5, FLOOR, 8.5, 0, 0);
            record("Reloaded 268800 from A and 32768 from the same chest, aux=7 and tags intact");
            return;
        }
        if (step == Step.RECONNECT) {
            require(
                a != playerA && b == playerB && a.isEntityAlive() && b.isEntityAlive(),
                "Expected only A to rejoin");
            verifyFinal(a, b);
            if (!observed("A", step) || !observed("B", step)) return;
            step = Step.EXIT;
            record("Both samples verified after reconnect, B stayed online");
            return;
        }
        require(a == playerA && b == playerB && a.isEntityAlive() && b.isEntityAlive(), "Unexpected player change");
        if (!observed("A", step) || !observed("B", step)) return;
        if (step == Step.RESTART || step == Step.HIGH) {
            boolean first = step == Step.RESTART;
            if (drop == null) {
                if (first) {
                    verifySaved(a, b);
                    drop = new EntityItem(b.worldObj, b.posX, FLOOR + 0.25, b.posZ, chest.decrStackSize(0, 1));
                    chest.markDirty();
                    drop.delayBeforeCanPickup = 10;
                    require(b.worldObj.spawnEntityInWorld(drop), "Could not spawn the loaded chest sample");
                } else {
                    A02DurabilityPair.requireSamples(b, 1);
                    int slot = A02DurabilityPair.findPlayerContainerSlot(b, 1);
                    require(slot >= 0, "B's pickup is not in the live player container");
                    ItemStack tossed = b.openContainer.getSlot(slot)
                        .decrStackSize(1);
                    drop = b.dropPlayerItemWithRandomChoice(tossed, false);
                    require(drop != null && drop.delayBeforeCanPickup > 0, "Forge rejected B's toss");
                    A02DurabilityPair.requireSamples(b);
                    b.sendContainerToPlayer(b.inventoryContainer);
                    // Swap the players while the normal toss delay runs. Only A can reach this entity.
                    b.playerNetServerHandler.setPlayerLocation(6.5, FLOOR, 8.5, 0, 0);
                    a.playerNetServerHandler.setPlayerLocation(10.5, FLOOR, 8.5, 0, 0);
                }
                drop.motionX = drop.motionY = drop.motionZ = 0;
                require(A02DurabilityPair.matches(drop.getEntityItem(), 1), "Entity lost damage or tags");
                return;
            }
            if (!drop.isDead) return;
            require(chest.getStackInSlot(0) == null, "A pickup duplicated the chest sample");
            requireNoDrops(a.worldObj);
            drop = null;
            if (first) {
                A02DurabilityPair.requireSamples(a, 3);
                A02DurabilityPair.requireSamples(b, 1);
                step = Step.HIGH;
                record("B picked up the real 32768 chest entity, A retained 268800");
            } else {
                verifyFinal(a, b);
                step = Step.RETURN;
                record("A picked up B's tossed 32768 entity, B has no sample");
            }
            return;
        }
        verifyFinal(a, b);
        if (step == Step.DROP) return;
        step = Step.DROP;
        record("Both clients acknowledged the transfer, A has each sample once, B and chest empty");
    }

    private void verifyFinal(EntityPlayerMP a, EntityPlayerMP b) {
        A02DurabilityPair.requireSamples(a, 1, 3);
        A02DurabilityPair.requireSamples(b);
        require(a.inventory.getItemStack() == null && b.inventory.getItemStack() == null, "Unexpected cursor stack");
        for (int i = 0; i < chest.getSizeInventory(); i++) require(chest.getStackInSlot(i) == null, "Chest not empty");
        requireNoDrops(a.worldObj);
    }

    private void requireNoDrops(World world) {
        for (Object entity : world.loadedEntityList) {
            if (!(entity instanceof EntityItem)) continue;
            EntityItem item = (EntityItem) entity;
            require(
                item.isDead || item.getEntityItem()
                    .getItem() != HighDurabilityTestItems.sample(),
                "Extra A02 drop");
        }
    }

    private void setup(EntityPlayerMP a, EntityPlayerMP b) {
        World world = a.worldObj;
        if (world.isRemote || a.dimension != 0 || world != b.worldObj)
            throw new AssertionError("Expected shared overworld");
        for (int x = 6; x <= 10; x++) {
            for (int z = 7; z <= 9; z++) {
                for (int y = FLOOR - 1; y <= FLOOR + 4; y++) {
                    if (!world.isAirBlock(x, y, z)) throw new AssertionError("Occupied A02 transaction area");
                }
            }
        }
        for (int x = 6; x <= 10; x++) {
            for (int z = 7; z <= 9; z++) {
                if (!world.setBlock(x, FLOOR - 1, z, Blocks.stone) || !world.setBlock(x, FLOOR + 4, z, Blocks.stone)) {
                    throw new AssertionError("Could not build isolated A02 test area");
                }
            }
        }
        if (!world.setBlock(8, FLOOR, 8, Blocks.chest)) throw new AssertionError("Could not place the A02 chest");
        chest = (TileEntityChest) world.getTileEntity(8, FLOOR, 8);
        if (chest == null) throw new AssertionError("A02 chest tile did not initialize");
        a.playerNetServerHandler.setPlayerLocation(7.5, FLOOR, 8.5, 0, 0);
        b.playerNetServerHandler.setPlayerLocation(9.5, FLOOR, 8.5, 0, 0);
        require(a.isEntityAlive() && b.isEntityAlive(), "Expected two surviving test clients");
    }

    private void openSample(int sample, boolean first) {
        chest.setInventorySlotContents(0, A02DurabilityPair.sample(sample));
        if (first) {
            playerA.displayGUIChest(chest);
            if (!(playerA.openContainer instanceof ContainerChest)
                || ((ContainerChest) playerA.openContainer).getLowerChestInventory() != chest) {
                throw new AssertionError("A02 did not open the real tile-entity chest");
            }
        } else {
            playerA.openContainer.detectAndSendChanges();
        }
        writeMarker("server", Step.OPEN, sample, "Opened actual chest for damage " + A02DurabilityPair.DAMAGES[sample]);
    }

    private void verifyConfirmations(int expectedCount) throws IOException {
        Path confirmations = directory.resolve("A02-confirmations.txt");
        if (!Files.isRegularFile(confirmations)) throw new AssertionError("No live S32 confirmations were recorded");
        List<String> lines = Files.readAllLines(confirmations, StandardCharsets.US_ASCII);
        if (lines.size() != expectedCount)
            throw new AssertionError("Expected " + expectedCount + " accepted S32 packets: " + lines);
        for (String line : lines) {
            String[] fields = line.split(",", -1);
            if (fields.length != 3 || Integer.parseInt(fields[0]) <= 0 || !"true".equals(fields[2])) {
                throw new AssertionError("Rejected or malformed live S32 confirmation: " + line);
            }
        }
    }

    private void writeMarker(String actor, Step stage, int item, String detail) {
        try {
            Files.write(
                A02DurabilityPair.marker(directory, round, actor, stage, item),
                detail.getBytes(StandardCharsets.UTF_8),
                StandardOpenOption.CREATE_NEW);
        } catch (IOException error) {
            throw new IllegalStateException(error);
        }
    }

    private boolean observed(String actor, Step stage, int item) {
        return Files.isRegularFile(A02DurabilityPair.marker(directory, round, actor, stage, item));
    }

    private void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private void finish() throws IOException {
        HostRuleCheck check = new HostRuleCheck() {

            @Override
            public String id() {
                return round == 1 ? "A02-01-pair-transaction" : "A02-01-pair-persistence-pickup";
            }

            @Override
            public void verify(HostTestContext context) throws Exception {
                if (round == 2) {
                    for (Step checkpoint : new Step[] { Step.RESTART, Step.HIGH, Step.RETURN, Step.DROP, Step.RECONNECT,
                        Step.EXIT }) {
                        require(
                            observed("server", checkpoint) && observed("A", checkpoint) && observed("B", checkpoint),
                            "Incomplete A02 persistence checkpoint " + checkpoint);
                    }
                    return;
                }
                if (!Files.isRegularFile(directory.resolve("A02-confirmations.txt"))) {
                    throw new AssertionError("Missing actual client S32 observations");
                }
                verifyConfirmations(A02DurabilityPair.DAMAGES.length * 2);
                for (int i = 0; i < A02DurabilityPair.DAMAGES.length; i++) {
                    if (!observed("A", Step.HIGH, i) || !observed("server", Step.RETURN, i)
                        || !observed("A", Step.RETURN, i)) {
                        throw new AssertionError("Incomplete transfer cycle at " + i);
                    }
                }
            }
        };
        HostRuleTestRunner.Report report = HostRuleTestRunner.runChecks(Collections.singletonList(check), null);
        HostTestReportWriter.write(directory.resolve("pair" + round + ".xml"), report);
        if (report.getPassed() != 1) throw new AssertionError("A02 transaction report did not pass");
        Files.createFile(directory.resolve("round" + round + ".ok"));
        finished = true;
        server.initiateShutdown();
    }
}
