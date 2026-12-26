package com.github.limingzxc.mitenewera.testing.pair;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.server.S09PacketHeldItemChange;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ServerConfigurationManager;
import net.minecraft.world.World;

import com.github.limingzxc.mitenewera.crafting.trial.TrialContainer;
import com.github.limingzxc.mitenewera.crafting.trial.TrialCrafting;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostRuleTestRunner;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.github.limingzxc.mitenewera.testing.HostTestReportWriter;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent.Phase;
import cpw.mods.fml.common.gameevent.TickEvent.ServerTickEvent;

/**
 * Two real windows on the same hand station and then on one shared flint bench. Check conservation again after a full
 * restart.
 */
public final class TrialPairServer extends PairSession {

    private final MinecraftServer server = MinecraftServer.getServer();
    private final ServerConfigurationManager players = server.getConfigurationManager();
    private EntityPlayerMP first;
    private EntityPlayerMP second;
    private int ticks;
    private int elapsed;
    private boolean started;
    private int retryElapsed = -1;
    private TrialContainer closedTable;
    private TrialContainer abandoned;
    private TrialContainer birch;
    private EntityItem refund;
    private int birchTicks;
    private int spruceTicks = -1;
    private boolean sawToss;

    TrialPairServer() {
        if (!trialGrid() || !"server".equals(role)
            || !server.isDedicatedServer()
            || !"pair-world".equals(server.getFolderName())
            || !"127.0.0.1".equals(server.getHostname())
            || server.getPort() != port) {
            throw new IllegalStateException("Trial pair requires the loopback test server");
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

    private void advance(EntityPlayerMP a, EntityPlayerMP b) throws IOException {
        if (++ticks > 2400) throw new AssertionError("Timed crafting timeout at " + step);
        if (step == Step.EXIT) {
            if (players.getCurrentPlayerCount() == 0 && both(step)) finish();
            return;
        }
        if (first == null) {
            if (a == null || b == null) return;
            first = a;
            second = b;
            require(a.worldObj == b.worldObj && a.dimension == 0, "Expected the same overworld");
            if (round == 1) prepare(a, b);
            else checkWood(a, b, true);
            record(
                round == 1 ? "Station and two sets of four fragments"
                    : "Reloaded both stations, four fragments, one flint and two planks and four sticks each");
            return;
        }
        if (step == Step.WOOD_LEAVE || step == Step.WOOD_REJOIN) {
            observeDisconnect(a, b);
            return;
        }
        require(first == a && second == b && a.isEntityAlive() && b.isEntityAlive(), "Unexpected player change");
        if (step == Step.WOOD_HANDOFF) observeHandoff(a, b);
        if (step == Step.WOOD_RETRY) {
            observeFreshOrder(a, b);
            return;
        }
        if (step == Step.TRIAL_RUN || step == Step.TRIAL_CANCEL || step == Step.TRIAL_FINISH) observeWork(b);
        if (step == Step.TRIAL_RETRY) {
            observeRetry(a, b);
            return;
        }
        if (!both(step)) return;
        switch (step) {
            case LOGIN:
                open(a, TrialPair.X);
                open(b, TrialPair.X);
                signal(Step.TRIAL_OPEN, "Two windows requested");
                break;
            case TRIAL_OPEN:
                require(
                    TrialPair.empty(a) && TrialPair.empty(b) && a.openContainer != b.openContainer,
                    "Missing independent empty grids");
                signal(Step.TRIAL_GRID, "Both clients opened private 3x3 grids");
                break;
            case TRIAL_GRID:
                require(TrialPair.order(a, true, false) && TrialPair.order(b, false, false), "Grid or preview shared");
                signal(Step.TRIAL_RUN, "Upper left and lower right grids, Shift did not take output");
                break;
            case TRIAL_RUN:
                require(
                    TrialPair.order(a, true, true) && TrialPair.order(b, false, true),
                    "Expected two running orders");
                signal(Step.TRIAL_CANCEL, "Both running, B elapsed=" + elapsed);
                break;
            case TRIAL_CANCEL:
                require(
                    TrialPair.order(a, true, false) && TrialPair.order(b, false, true),
                    "Cancel affected the other order");
                signal(Step.TRIAL_FINISH, "A retains all inputs, B elapsed=" + elapsed);
                break;
            case TRIAL_FINISH:
                require(
                    elapsed == TrialPair.PERIOD && TrialPair.order(a, true, false) && drops(a.worldObj) == 0,
                    "Expected canceled A and exactly one finished order");
                signal(Step.TRIAL_RETRY, "One flint after " + elapsed + " ticks, restart A with four fragments");
                break;
            case TRIAL_CLOSE:
                require(TrialPair.cleared(closedTable), "Closed order resumed");
                require(
                    TrialPair.settled(a, true) && TrialPair.settled(b, false) && drops(a.worldObj) == 0,
                    "Expected four recovered fragments and one flint");
                // Try the closed window against a real occupied inventory slot after the pickup.
                int slot = 10;
                while (slot < 46 && !closedTable.getSlot(slot)
                    .getHasStack()) slot++;
                require(slot < 46 && closedTable.slotClick(slot, 0, 0, a) == null, "Closed window accepted a click");
                closedTable.onContainerClosed(a);
                require(
                    TrialPair.cleared(closedTable) && TrialPair.settled(a, true) && drops(a.worldObj) == 0,
                    "Replayed close or click changed recovered fragments");
                for (EntityPlayerMP player : new EntityPlayerMP[] { a, b }) {
                    require(player.inventory.getStackInSlot(35) == null, "Supply slot occupied");
                    player.inventory.setInventorySlotContents(35, TrialPair.log(player == a));
                    player.inventoryContainer.detectAndSendChanges();
                }
                signal(Step.LOG_SUPPLY, "Supplied spruce and birch for native crafting");
                break;
            case LOG_SUPPLY:
                require(
                    TrialPair.vanillaReady(a, true, false) && TrialPair.vanillaReady(b, false, false),
                    "Wood supply was not synchronized");
                signal(Step.LOG_GRID, "Both clients see logs in slot 35");
                break;
            case LOG_GRID:
            case PLANK_GRID:
                boolean sticks = step == Step.PLANK_GRID;
                if (!TrialPair.blocked(a, true, sticks) || !TrialPair.blocked(b, false, sticks)) return;
                signal(sticks ? Step.PLANK_RETURN : Step.LOG_RETURN, "Both native results empty, inputs intact");
                break;
            case LOG_RETURN:
                if (!TrialPair.vanillaReady(a, true, false) || !TrialPair.vanillaReady(b, false, false)) return;
                open(a, TrialPair.X + 1);
                open(b, TrialPair.X + 1);
                signal(Step.WOOD_OPEN, "Both logs recovered, opening flint bench");
                break;
            case WOOD_OPEN:
                require(
                    TrialPair.suppliedWood(a, true) && TrialPair.suppliedWood(b, false)
                        && a.openContainer != b.openContainer,
                    "Wrong flint windows or wood supply");
                signal(Step.WOOD_GRID, "Both flint grids empty");
                break;
            case WOOD_GRID:
                require(
                    TrialPair.woodOrder(a, true, false) && TrialPair.woodOrder(b, false, false),
                    "Wrong wood preview or input");
                signal(Step.WOOD_RUN, "One log each in center, four matching planks in each preview");
                break;
            case WOOD_RUN:
                require(
                    TrialPair.woodOrder(a, true, true) && TrialPair.woodOrder(b, false, true),
                    "Wrong running wood order");
                abandoned = TrialPair.table(a);
                birch = TrialPair.table(b);
                birchTicks = birch.elapsed();
                signal(Step.WOOD_LEAVE, "Two active orders, A=" + abandoned.elapsed() + "/41 B=" + birchTicks + "/41");
                break;
            case WOOD_HANDOFF:
                require(
                    sawToss && singleSpruce(a.worldObj) == null
                        && TrialPair.recoveredSpruce(a, false)
                        && TrialPair.woodDone(b, false),
                    "Log did not transfer exactly once");
                open(a, TrialPair.X + 1);
                signal(Step.WOOD_REOPEN, "A picked up B's toss, no loose items, reopening the flint bench");
                break;
            case WOOD_REOPEN:
                require(
                    TrialPair.table(a) != abandoned && TrialPair.woodOrder(a, true, false)
                        && TrialPair.cleared(abandoned)
                        && TrialPair.woodDone(b, false),
                    "Order resumed on reconnect");
                signal(Step.WOOD_RETRY, "Fresh quote at 0/41, no old progress or extra output");
                break;
            case WOOD_FINISH:
                require(
                    TrialPair.woodDone(a, true) && TrialPair.woodDone(b, false) && drops(a.worldObj) == 0,
                    "Missing planks");
                signal(Step.STICK_GRID, "Both grids empty, A has four spruce and B four birch planks");
                break;
            case STICK_GRID:
                require(
                    TrialPair.stickOrder(a, true, false) && TrialPair.stickOrder(b, false, false),
                    "Stick previews");
                signal(Step.STICK_RUN, "Each player has two planks left in inventory");
                break;
            case STICK_RUN:
                require(
                    TrialPair.stickOrder(a, true, true) && TrialPair.stickOrder(b, false, true),
                    "Early stick output");
                signal(Step.STICK_FINISH, "Both stick orders in progress");
                break;
            case STICK_FINISH:
                checkWood(a, b, false);
                signal(Step.WOOD_CLOSE, "Both grids empty, each player has four sticks and two matching planks");
                break;
            case WOOD_CLOSE:
                checkWood(a, b, true);
                // File markers can overtake the pending window-0 slot updates on the wire.
                for (EntityPlayerMP player : new EntityPlayerMP[] { a, b }) {
                    require(player.inventory.currentItem != TrialPair.SYNC_SLOT, "Unexpected initial hotbar slot");
                    player.inventoryContainer.detectAndSendChanges();
                    player.inventory.currentItem = TrialPair.SYNC_SLOT;
                    player.playerNetServerHandler.sendPacket(new S09PacketHeldItemChange(TrialPair.SYNC_SLOT));
                }
                signal(Step.PLANK_GRID, "Try both remaining planks in each vanilla grid");
                break;
            case PLANK_RETURN:
                if (!TrialPair.vanillaReady(a, true, true) || !TrialPair.vanillaReady(b, false, true)) return;
                checkWood(a, b, true);
                signal(Step.EXIT, "All hand and wood products conserved after close");
                break;
            case RESTART:
                checkWood(a, b, true);
                signal(Step.EXIT, "Both inventories stable after server restart");
                break;
            default:
                throw new IllegalStateException("Unexpected trial pair step " + step);
        }
    }

    /** D02-02. Close synchronously at the host's penultimate tick, independent of client progress latency. */
    private void observeRetry(EntityPlayerMP a, EntityPlayerMP b) throws IOException {
        require(TrialPair.empty(b) && TrialPair.inventory(b, 0, true), "B lost its finished order");
        TrialContainer table = TrialPair.table(a);
        require(table != null && drops(a.worldObj) == 0, "Window lost or materials dropped before close");
        if (!table.running()) {
            require(retryElapsed == -1 && TrialPair.order(a, true, false), "Restart lost inputs or completed early");
            return;
        }
        retryElapsed++;
        require(
            TrialPair.matches(a, true, true) && table.elapsed() == retryElapsed,
            "Restart progress or inputs changed at tick " + retryElapsed);
        if (retryElapsed != TrialPair.PERIOD - 1) return;
        require(both(step), "Clients did not observe the restarted order");
        closedTable = table;
        a.closeScreen();
        require(
            a.openContainer == a.inventoryContainer && !table.canInteractWith(a)
                && TrialPair.cleared(table)
                && TrialPair.inventory(a, 0, false)
                && drops(a.worldObj) == 4,
            "Expected empty preview and grid, four dropped fragments and no flint");
        require(table.slotClick(0, 0, 0, a) == null, "Closed preview accepted a click");
        table.onContainerClosed(a);
        require(
            TrialPair.cleared(table) && TrialPair.inventory(a, 0, false)
                && drops(a.worldObj) == 4
                && TrialPair.empty(b)
                && TrialPair.inventory(b, 0, true),
            "Duplicate close changed drops or B's product");
        signal(Step.TRIAL_CLOSE, "Server closed A at " + retryElapsed + "/50, replay left four drops and B's flint");
    }

    /** Only the connection is closed. B must finish on the original clock and pick up A's one returned input. */
    private void observeDisconnect(EntityPlayerMP a, EntityPlayerMP b) throws IOException {
        require(second == b && b.isEntityAlive() && TrialPair.table(b) == birch, "B lost its original window");
        if (step == Step.WOOD_REJOIN) {
            require(TrialPair.carryingSpruce(b) && singleSpruce(b.worldObj) == null, "Refund changed before handoff");
            if (a == null || !both(step)) return;
            require(
                a != first && first.getUniqueID()
                    .equals(a.getUniqueID()) && TrialPair.settled(a, true) && TrialPair.cleared(abandoned),
                "Rejoin restored a stale order or log");
            first = a;
            position(a, 3.5);
            position(b, 1.5);
            signal(Step.WOOD_HANDOFF, "A returned with four fragments only, B has the log and four planks");
            return;
        }
        if (birchTicks < TrialPair.WOOD_PERIOD) birchTicks++;
        if (birchTicks < TrialPair.WOOD_PERIOD) {
            require(
                TrialPair.woodOrder(b, false, true) && birch.elapsed() == birchTicks,
                "A's disconnect interrupted B at " + birchTicks);
        } else {
            require(TrialPair.empty(b), "B did not finish at 41/41");
        }
        if (a != null) {
            require(
                a == first && TrialPair.table(a) == abandoned
                    && TrialPair.woodOrder(a, true, true)
                    && singleSpruce(a.worldObj) == null,
                "Order lost before disconnect");
            return;
        }
        if (refund == null) {
            require(
                TrialPair.cleared(abandoned) && TrialPair.inventory(first, 4, false),
                "Disconnected window still active, or issued output");
            refund = singleSpruce(b.worldObj);
            require(refund != null && birchTicks < TrialPair.WOOD_PERIOD, "Missing refund or late disconnect");
            abandoned.onContainerClosed(first);
            require(
                singleSpruce(b.worldObj) == refund && TrialPair.cleared(abandoned),
                "Repeated cleanup changed the refund");
        }
        if (birchTicks < TrialPair.WOOD_PERIOD) {
            require(singleSpruce(b.worldObj) == refund, "Refund changed while B was working");
            return;
        }
        if (!refund.isDead) {
            require(singleSpruce(b.worldObj) == refund && TrialPair.woodDone(b, false), "Missing log or birch planks");
            if (b.getDistanceSqToEntity(refund) > 1) position(b, 3.5);
            return;
        }
        require(singleSpruce(b.worldObj) == null && TrialPair.carryingSpruce(b), "B did not collect exactly one log");
        if (both(step)) signal(Step.WOOD_REJOIN, "A offline, grid cleared, one spruce refund collected by B at 41/41");
    }

    private void observeHandoff(EntityPlayerMP a, EntityPlayerMP b) {
        require(TrialPair.table(b) == birch && TrialPair.cleared(abandoned), "Window changed during transfer");
        EntityItem log = singleSpruce(a.worldObj);
        if (log != null) {
            require(
                log != refund && TrialPair.settled(a, true) && TrialPair.woodDone(b, false),
                "Toss duplicated or changed the log");
            if (!sawToss) position(b, -2.5);
            sawToss = true;
        } else if (!sawToss) {
            require(TrialPair.carryingSpruce(b) && TrialPair.settled(a, true), "Transfer skipped the drop");
        } else {
            require(TrialPair.recoveredSpruce(a, false) && TrialPair.woodDone(b, false), "Unexpected pickup");
        }
    }

    private void observeFreshOrder(EntityPlayerMP a, EntityPlayerMP b) throws IOException {
        require(
            TrialPair.woodDone(b, false) && TrialPair.cleared(abandoned) && drops(a.worldObj) == 0,
            "Unexpected state on fresh order");
        TrialContainer table = TrialPair.table(a);
        if (spruceTicks < 0 && !table.running()) {
            require(TrialPair.woodOrder(a, true, false), "Missing fresh order");
            return;
        }
        if (++spruceTicks == TrialPair.WOOD_PERIOD) {
            require(both(step) && TrialPair.woodDone(a, true), "A did not finish at 41/41");
            signal(Step.WOOD_FINISH, "New order ran all 41 ticks, four planks per player");
            return;
        }
        require(
            table.running() && table.elapsed() == spruceTicks && TrialPair.woodMatches(a, true, true),
            "Old progress or early result at " + spruceTicks);
    }

    private static void position(EntityPlayerMP player, double dz) {
        player.playerNetServerHandler.setPlayerLocation(TrialPair.X + .5, TrialPair.Y, TrialPair.Z + dz, 0, 0);
    }

    private static EntityItem singleSpruce(World world) {
        EntityItem log = null;
        for (Object value : world.loadedEntityList) {
            if (!(value instanceof EntityItem)) continue;
            EntityItem item = (EntityItem) value;
            if (item.isDead) continue;
            require(
                log == null && ItemStack.areItemStacksEqual(item.getEntityItem(), TrialPair.log(true)),
                "Expected at most one loose spruce log");
            log = item;
        }
        return log;
    }

    private void observeWork(EntityPlayerMP b) {
        TrialContainer table = TrialPair.table(b);
        require(table != null, "B lost its window");
        if (table.running()) {
            // The start click may arrive after this tick's player update. It must not earn a tick.
            if (!started) {
                started = true;
            } else {
                elapsed++;
            }
            require(
                table.elapsed() == elapsed && elapsed < TrialPair.PERIOD && TrialPair.matches(b, false, true),
                "B progress, preview or inputs changed: expected " + elapsed + " got " + table.elapsed());
        } else if (elapsed == 0) {
            require(!started && TrialPair.order(b, false, false), "Early output or order lost");
        } else {
            if (elapsed == TrialPair.PERIOD - 1) elapsed++;
            require(
                elapsed == TrialPair.PERIOD && TrialPair.empty(b) && TrialPair.inventory(b, 0, true),
                "Wrong completion tick or output");
        }
    }

    private void prepare(EntityPlayerMP a, EntityPlayerMP b) {
        World world = a.worldObj;
        int x = TrialPair.X, y = TrialPair.Y, z = TrialPair.Z;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -4; dz <= 4; dz++) world.setBlock(x + dx, y - 1, z + dz, Blocks.stone);
            // A faces a wall to keep the real close-window drops inside pickup range.
            for (int dy = 0; dy <= 2; dy++) world.setBlock(x + dx, y + dy, z + 4, Blocks.stone);
        }
        require(
            world.isAirBlock(x, y, z) && world.setBlock(x, y, z, TrialCrafting.station()),
            "Station placement failed");
        require(
            world.isAirBlock(x + 1, y, z) && world.setBlock(x + 1, y, z, TrialPair.flintBench()),
            "Flint bench placement failed");
        for (EntityPlayerMP player : new EntityPlayerMP[] { a, b }) {
            require(
                !player.capabilities.isCreativeMode && TrialPair.inventory(player, 0, false),
                "Expected fresh survival inventory");
            for (int slot = 9; slot <= 12; slot++)
                player.inventory.setInventorySlotContents(slot, TrialPair.fragment());
            player.sendContainerToPlayer(player.inventoryContainer);
            player.playerNetServerHandler.setPlayerLocation(x + .5, y, z + (player == a ? 3.5 : -2.5), 0, 0);
        }
    }

    private void open(EntityPlayerMP player, int x) {
        require(
            player.theItemInWorldManager
                .activateBlockOrUseItem(player, player.worldObj, null, x, TrialPair.Y, TrialPair.Z, 3, .5f, .5f, 1f),
            "Activation failed");
    }

    private int drops(World world) {
        int count = 0;
        for (Object value : world.loadedEntityList) {
            if (!(value instanceof EntityItem)) continue;
            EntityItem item = (EntityItem) value;
            if (item.isDead) continue;
            ItemStack stack = item.getEntityItem();
            require(TrialPair.fragments(stack), "Unexpected dropped output or stack");
            count += stack.stackSize;
        }
        return count;
    }

    private void checkWood(EntityPlayerMP a, EntityPlayerMP b, boolean closed) {
        require(
            TrialPair.sticksDone(a, true, closed) && TrialPair.sticksDone(b, false, closed) && drops(a.worldObj) == 0,
            "Station or final inventories changed");
    }

    private void finish() throws IOException {
        List<HostRuleCheck> checks = new ArrayList<>();
        if (round == 1) {
            checks.add(check("D02-03-pair-disconnect", Step.WOOD_RUN, Step.WOOD_LEAVE, Step.WOOD_REJOIN));
            checks.add(
                check("D02-04-pair-handoff", Step.WOOD_HANDOFF, Step.WOOD_REOPEN, Step.WOOD_RETRY, Step.WOOD_FINISH));
            checks.add(check("D05-02-pair-logs", Step.LOG_SUPPLY, Step.LOG_GRID, Step.LOG_RETURN));
            checks.add(check("D05-03-pair-planks", Step.PLANK_GRID, Step.PLANK_RETURN));
            checks
                .add(check("D06-03-pair-sticks", Step.STICK_GRID, Step.STICK_RUN, Step.STICK_FINISH, Step.WOOD_CLOSE));
            checks.add(check("D06-01-pair-private-grids", Step.LOGIN, Step.TRIAL_OPEN, Step.TRIAL_GRID));
            checks.add(check("D06-01-pair-isolated-progress", Step.TRIAL_RUN, Step.TRIAL_CANCEL));
            checks.add(check("D06-01-pair-completion", Step.TRIAL_FINISH, Step.TRIAL_CLOSE, Step.EXIT));
            checks.add(check("D02-02-pair-forced-close", Step.TRIAL_RETRY, Step.TRIAL_CLOSE, Step.LOG_SUPPLY));
            checks.add(
                check(
                    "D06-02-pair-wood",
                    Step.WOOD_OPEN,
                    Step.WOOD_GRID,
                    Step.WOOD_RUN,
                    Step.WOOD_FINISH,
                    Step.WOOD_CLOSE));
        } else {
            checks.add(check("D06-03-pair-saved", Step.RESTART, Step.EXIT));
            checks.add(check("D06-01-pair-restart", Step.RESTART, Step.EXIT));
            checks.add(check("D06-02-pair-saved", Step.RESTART, Step.EXIT));
        }
        HostRuleTestRunner.Report report = HostRuleTestRunner.runChecks(checks, null);
        HostTestReportWriter.write(directory.resolve("pair" + round + ".xml"), report);
        if (report.getFailed() != 0) throw new AssertionError("Trial pair checks failed");
        Files.createFile(directory.resolve("round" + round + ".ok"));
        finished = true;
        server.initiateShutdown();
    }

    private HostRuleCheck check(String name, Step... steps) {
        return new HostRuleCheck() {

            @Override
            public String id() {
                return name;
            }

            @Override
            public void verify(HostTestContext context) {
                for (Step action : steps) require(both(action) && observed(role, action), id() + " " + action);
            }
        };
    }

    private void signal(Step next, String detail) throws IOException {
        step = next;
        ticks = 0;
        record(detail);
    }

    private boolean both(Step marker) {
        return observed("A", marker) && observed("B", marker);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
