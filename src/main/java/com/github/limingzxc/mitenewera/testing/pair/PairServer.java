package com.github.limingzxc.mitenewera.testing.pair;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ServerConfigurationManager;
import net.minecraft.util.DamageSource;

import com.github.limingzxc.mitenewera.network.PlayerStateNetwork;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostRuleTestRunner;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.github.limingzxc.mitenewera.testing.HostTestReportWriter;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent.Phase;
import cpw.mods.fml.common.gameevent.TickEvent.ServerTickEvent;

/** Drives only the dedicated server launched by run_pair.py. */
public final class PairServer extends PairSession {

    private final MinecraftServer server = MinecraftServer.getServer();
    private final ServerConfigurationManager players = server.getConfigurationManager();
    private int ticks;
    private String winner;
    private EntityPlayerMP original;
    private EntityPlayerMP observer;
    private QueuedSnapshotPair queuedSnapshot;

    public static void registerIfEnabled() {
        if (!"server".equals(System.getProperty("mitenewera.pairTest"))) return;
        FMLCommonHandler.instance()
            .bus()
            .register(
                foodSession() ? new JumpSyncPairServer()
                    : a02Durability() ? new A02DurabilityPairServer()
                        : trialGrid() ? new TrialPairServer() : new PairServer());
    }

    private PairServer() {
        if (!server.isDedicatedServer() || !"pair-world".equals(server.getFolderName())
            || !"127.0.0.1".equals(server.getHostname())
            || server.getPort() != port) {
            throw new IllegalStateException("Pair tests require the loopback test server");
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
        if (++ticks > 3600) throw new AssertionError("Timeout " + PairState.describe(a) + " " + PairState.describe(b));
        if (step == Step.EXIT) {
            if (both(step) && players.getCurrentPlayerCount() == 0) finish();
            return;
        }
        if (observer != null && (b != observer || !PairState.matches(b, false, PairState.Life.INITIAL))) {
            throw new AssertionError("Observer changed " + PairState.describe(b));
        }
        if (step == Step.LEAVE || step == Step.LOGOUT) {
            if (step == Step.LEAVE) queuedSnapshot.confirmHeld();
            if (a == null && both(step)) {
                signal(step == Step.LEAVE ? Step.RECONNECT : Step.RELOAD, "A offline, B stayed online");
            }
            return;
        }
        if (a == null || b == null) return;
        if (observer == null) {
            observer = b;
            if (round == 1) {
                PairKiln.setup(a, b);
                PairRepair.place(a.worldObj);
                seed(a, true);
                seed(b, false);
            } else {
                boolean wonA = Files.isRegularFile(directory.resolve("winner-A"));
                if (wonA == Files.isRegularFile(directory.resolve("winner-B")))
                    throw new AssertionError("Missing winner");
                winner = wonA ? "A" : "B";
                PairRepair.requireResult(a, b, winner, true);
            }
            signal(
                step,
                states(a, b) + (round == 2 ? "\nB reloaded 4 bricks and one copper pickaxe, damage 2000" : ""));
            return;
        }
        if (step == Step.CLICK) {
            if (ticks < 40) return;
            winner = PairKiln.winner(a, b);
            if (winner == null) return;
            Files.createFile(directory.resolve("winner-" + winner));
            signal(Step.KILN, "Four ingots to " + winner + ", both transactions unlocked");
            return;
        }
        if (step == Step.DEATH) {
            if (!both(step) || original == a || !a.isEntityAlive()) return;
            PairRepair.requireResult(a, b, winner, true);
            PairOrbs.requireTotal(a, 6);
            PairOrbs.standBack(a);
            PairOrbs.enter(b);
            PairSnapshots.checkRebind(original, a);
            signal(Step.RESPAWN, "Same ID, old player refused on rebound connection\n" + states(a, b));
            return;
        }
        if (!both(step)) return;
        if (a.dimension != (step == Step.NETHER ? -1 : 0)) throw new AssertionError("Unexpected dimension");
        if (step.compareTo(Step.REPAIR) >= 0) PairRepair.requireResult(a, b, winner, step.compareTo(Step.RESPAWN) >= 0);
        String state = states(a, b);
        switch (step) {
            case LOGIN:
                if (ticks < 40) return;
                a.addExperience(32768 - 19);
                signal(Step.HIGH, PairState.describe(a));
                break;
            case HIGH:
                a.addExperience(19 - 32768);
                PairKiln.open(a, b);
                signal(Step.OPEN, "Shared kiln, four ingots");
                break;
            case OPEN:
                signal(Step.CLICK, "Shift-click output");
                // Keep the next host tick pending until both local predictions exist.
                long deadline = System.nanoTime() + 3000000000L;
                while (!both(step)) {
                    if (System.nanoTime() > deadline) throw new AssertionError("Missing concurrent click");
                    Thread.sleep(5);
                }
                break;
            case KILN:
                if (!winner.equals(PairKiln.winner(a, b))) throw new AssertionError("Unstable inventory");
                PairKiln.supply(b);
                signal(Step.CLAY, "B to Shift-load four clay balls and one charcoal");
                break;
            case CLAY:
                if (!PairKiln.fired(a, b)) return;
                signal(Step.BRICKS, "Four bricks on tick 200, charcoal heat 1, 1401 ticks left");
                break;
            case BRICKS:
                signal(Step.BRICK_TAKE, "B takes the batch, A retries the empty slot");
                break;
            case BRICK_TAKE:
                if (ticks < 20 || !PairKiln.view(a, false) || !PairKiln.view(b, false)) return;
                if (!PairKiln.settled(a, b, winner, true)) throw new AssertionError("Brick transfer changed inventory");
                original = a;
                queuedSnapshot = QueuedSnapshotPair.arm(directory, original);
                signal(Step.LEAVE, "B received 4 bricks exactly once, close both windows and disconnect A");
                break;
            case RECONNECT:
                if (a == original || !PairKiln.settled(a, b, winner, true))
                    throw new AssertionError("Rejoin lost inventory");
                if (!queuedSnapshot.afterReconnect(a)) return;
                PairRepair.open(a, b);
                signal(Step.BENCH, "Shared copper bench, two private grids");
                break;
            case BENCH:
                if (!PairRepair.preview(b, false, "B".equals(winner))) return;
                signal(Step.PREVIEW, "B damage 3800 + 3000, preview 2000, Shift took nothing");
                break;
            case PREVIEW:
                if (!PairRepair.preview(b, true, "B".equals(winner))) return;
                signal(Step.WORK, "B started 174 ticks, both inputs intact");
                break;
            case WORK:
                if (!PairRepair.empty(a) || !PairKiln.inventory(a, "A".equals(winner)))
                    throw new AssertionError("Private grid leaked to A");
                if (PairRepair.preview(b, true, "B".equals(winner))) return;
                if (!PairRepair.empty(b)) throw new AssertionError("Repair did not settle exactly once");
                PairRepair.requireResult(a, b, winner, false);
                signal(Step.REPAIR, "B received one copper pickaxe, damage 2000\n" + state);
                break;
            case REPAIR:
                if (a.openContainer != a.inventoryContainer || b.openContainer != b.inventoryContainer) return;
                PairSnapshots.remember(a);
                players.transferPlayerToDimension(a, -1);
                signal(Step.NETHER, states(a, b));
                break;
            case NETHER:
                players.transferPlayerToDimension(a, 0);
                signal(Step.RETURN, states(a, b));
                break;
            case RETURN:
                signal(Step.REPLAY_RETURN, PairSnapshots.replay(a));
                break;
            case REPLAY_RETURN:
                PairSnapshots.remember(a);
                original = a;
                PairOrbs.prepare(a);
                if (!a.attackEntityFrom(DamageSource.outOfWorld, 1000) || a.getHealth() > 0)
                    throw new AssertionError("Expected ordinary survival death");
                signal(Step.DEATH, state);
                break;
            case RESPAWN:
                signal(Step.REPLAY_RESPAWN, PairSnapshots.replay(a));
                break;
            case REPLAY_RESPAWN:
                if (ticks < 40) return;
                signal(Step.DROP, state + "\n" + PairOrbs.checkRejection(b));
                break;
            case DROP:
            case RECOVER:
                PairOrbs.requireTotal(a, round == 1 ? 6 : 0);
                original = a;
                signal(Step.LOGOUT, state);
                break;
            case RELOAD:
                if (original == a) throw new AssertionError("Expected new player after logout");
                PairOrbs.requireTotal(a, round == 1 ? 6 : 0);
                signal(Step.EXIT, state);
                break;
            case RESTART:
                if (ticks < 40) return;
                if (!PairKiln.emptyKiln(b)) throw new AssertionError("Kiln reloaded consumed materials");
                String refusal = PairOrbs.checkRejection(b);
                PairOrbs.standBack(b);
                PairOrbs.enter(a);
                signal(Step.RECOVER, state + "\n" + refusal + "\nOwner entering chamber");
                break;
            default:
                throw new IllegalStateException(step.name());
        }
    }

    private static void seed(EntityPlayerMP player, boolean a) {
        PairState.seed(player, a);
        if (!PlayerStateNetwork.sendTo(player, PlayerStateModule.get(player))) {
            throw new AssertionError("Connected player rejected initial snapshot");
        }
    }

    private String states(EntityPlayerMP a, EntityPlayerMP b) {
        String values = PairState.describe(a) + "\n" + PairState.describe(b);
        if (!PairState.matches(a, true, life()) || !PairState.matches(b, false, PairState.Life.INITIAL)
            || b.dimension != 0
            || !b.isEntityAlive()
            || !a.isEntityAlive()) throw new AssertionError(values);
        return values;
    }

    private void signal(Step next, String details) throws IOException {
        step = next;
        ticks = 0;
        record(details);
    }

    private boolean both(Step checkpoint) {
        return observed("A", checkpoint) && observed("B", checkpoint);
    }

    private void finish() throws IOException {
        List<HostRuleCheck> checks = new ArrayList<>();
        if (round == 1) {
            checks.add(check(Step.LOGIN));
            checks.add(check(Step.HIGH));
            checks.add(new HostRuleCheck() {

                @Override
                public String id() {
                    return "A03-01-retry-stop";
                }

                @Override
                public void verify(HostTestContext context) throws IOException {
                    String detail = new String(Files.readAllBytes(marker("A", Step.HIGH)), StandardCharsets.UTF_8);
                    if (!PairSnapshots.retryAccepted() || !both(Step.HIGH) || !detail.contains(" retry-stop=")) {
                        throw new AssertionError("Missing client retry evidence");
                    }
                }
            });
            checks.add(check(Step.KILN, Step.OPEN, Step.CLICK, Step.CLAY, Step.BRICKS, Step.BRICK_TAKE));
            checks.add(check(Step.RECONNECT, Step.LEAVE));
            checks.add(queuedSnapshot);
            checks.add(check(Step.REPAIR, Step.BENCH, Step.PREVIEW, Step.WORK));
            checks.add(check(Step.NETHER, Step.RETURN));
            checks.add(check(Step.RESPAWN, Step.DEATH, Step.LOGOUT, Step.RELOAD));
            checks.add(check(Step.REPLAY_RESPAWN, Step.REPLAY_RETURN));
            checks.add(check(Step.DROP));
        } else {
            checks.add(check(Step.RESTART));
            checks.add(check(Step.RECOVER, Step.LOGOUT, Step.RELOAD));
        }
        HostRuleTestRunner.Report report = HostRuleTestRunner.runChecks(checks, null);
        HostTestReportWriter.write(directory.resolve("pair" + round + ".xml"), report);
        if (report.getFailed() != 0) throw new AssertionError("Incomplete pair test");
        Files.createFile(directory.resolve("round" + round + ".ok"));
        finished = true;
        server.initiateShutdown();
    }

    private HostRuleCheck check(Step name, Step... required) {
        return new HostRuleCheck() {

            @Override
            public String id() {
                if (name == Step.REPLAY_RESPAWN) return "A03-01-snapshot-generation";
                if (name == Step.HIGH) return "B01-03-high";
                if (name == Step.REPAIR) return "E04-03-repair";
                String prefix = name == Step.DROP || name == Step.RECOVER ? "E03-03-" : "E06-01-";
                return prefix + name.name()
                    .toLowerCase(Locale.ROOT);
            }

            @Override
            public void verify(HostTestContext context) {
                require(name);
                for (Step action : required) require(action);
            }

            private void require(Step action) {
                if (!both(action) || !observed(role, action)) throw new AssertionError(action);
            }
        };
    }
}
