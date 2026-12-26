package com.github.limingzxc.mitenewera.testing.pair;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;

import com.github.limingzxc.mitenewera.MiteNewEra;
import com.github.limingzxc.mitenewera.player.metabolism.FoodStatsBridge;
import com.github.limingzxc.mitenewera.player.progression.ProgressionBridge;

/** One fresh directory per test. Files coordinate actions only. Player data travels over Forge. */
abstract class PairSession {

    enum Step {
        LOGIN,
        HIGH,
        OPEN,
        CLICK,
        KILN,
        CLAY,
        BRICKS,
        BRICK_TAKE,
        LEAVE,
        RECONNECT,
        BENCH,
        PREVIEW,
        WORK,
        REPAIR,
        NETHER,
        RETURN,
        REPLAY_RETURN,
        DEATH,
        RESPAWN,
        REPLAY_RESPAWN,
        DROP,
        RESTART,
        RECOVER,
        LOGOUT,
        RELOAD,
        EXIT,
        JUMP,
        SPRINT,
        DEPLETED,
        RESTORED,
        DIG,
        HALT,
        BOARD,
        ROW_FORWARD,
        COAST,
        ROW_BACK,
        REST,
        DISEMBARK,
        PLACE,
        SETTLE,
        COPPER_RETRY,
        COPPER_FINISH,
        TRIAL_OPEN,
        TRIAL_GRID,
        TRIAL_RUN,
        TRIAL_CANCEL,
        TRIAL_FINISH,
        TRIAL_RETRY,
        TRIAL_CLOSE,
        LOG_SUPPLY,
        LOG_GRID,
        LOG_RETURN,
        WOOD_OPEN,
        PLANK_GRID,
        PLANK_RETURN,
        WOOD_GRID,
        WOOD_RUN,
        WOOD_LEAVE,
        WOOD_REJOIN,
        WOOD_HANDOFF,
        WOOD_REOPEN,
        WOOD_RETRY,
        WOOD_FINISH,
        STICK_GRID,
        STICK_RUN,
        STICK_FINISH,
        WOOD_CLOSE,
        PLANT,
        MEAL_END,
        TASTE,
        RELEASE,
        EAT,
        WATER,
        POISON
    }

    final String role = System.getProperty("mitenewera.pairTest");
    final Path directory = Paths.get(System.getProperty("mitenewera.pairDir"));
    final int port = Integer.getInteger("mitenewera.pairPort", 0);
    final int round = Files.isRegularFile(directory.resolve("round1.ok")) ? 2 : 1;
    Step step = round == 1 ? Step.LOGIN : Step.RESTART;
    boolean finished;

    static boolean jumpSync() {
        return "jump-sync".equals(System.getProperty("mitenewera.pairScenario"));
    }

    static boolean energySync() {
        return "energy-sync".equals(System.getProperty("mitenewera.pairScenario"));
    }

    static boolean coldWater() {
        return "cold-water".equals(System.getProperty("mitenewera.pairScenario"));
    }

    static boolean poisonSync() {
        return "poison-sync".equals(System.getProperty("mitenewera.pairScenario"));
    }

    static boolean copperSync() {
        return "copper-sync".equals(System.getProperty("mitenewera.pairScenario"));
    }

    static boolean miningSync() {
        return copperSync() || "mining-sync".equals(System.getProperty("mitenewera.pairScenario"));
    }

    static boolean rowingSync() {
        return "rowing-sync".equals(System.getProperty("mitenewera.pairScenario"));
    }

    static boolean placementSync() {
        return "placement-sync".equals(System.getProperty("mitenewera.pairScenario"));
    }

    static boolean seedUse() {
        return "seed-use".equals(System.getProperty("mitenewera.pairScenario"));
    }

    static boolean stewUse() {
        return "stew-use".equals(System.getProperty("mitenewera.pairScenario"));
    }

    static boolean foodUse() {
        return seedUse() || stewUse() || "food-use".equals(System.getProperty("mitenewera.pairScenario"));
    }

    static boolean foodSession() {
        return foodUse() || jumpSync()
            || energySync()
            || coldWater()
            || poisonSync()
            || miningSync()
            || placementSync()
            || rowingSync();
    }

    static boolean a02Durability() {
        return "a02-durability".equals(System.getProperty("mitenewera.pairScenario"));
    }

    static boolean trialGrid() {
        return "trial-grid".equals(System.getProperty("mitenewera.pairScenario"));
    }

    PairSession() {
        boolean foodSession = foodSession();
        if (!Boolean.getBoolean("mitenewera.enableHostTests") || Boolean.getBoolean("mitenewera.copperCamp")
            || FoodStatsBridge.isEnabled() != foodSession
            || (foodSession && round != 1)
            || (!foodSession && !a02Durability()
                && !trialGrid()
                && !"default".equals(System.getProperty("mitenewera.pairScenario", "default")))
            || !ProgressionBridge.isEnabled()
            || port <= 0
            || !directory.resolve(role)
                .equals(
                    Paths.get("")
                        .toAbsolutePath())
            || !directory.getFileName()
                .toString()
                .matches("[0-9]{8}T[0-9]{6}[.][0-9]{6}Z")
            || !directory.getParent()
                .endsWith(Paths.get("build", "pair"))) {
            throw new IllegalStateException("Expected a disposable pair test directory and isolated fixture flags");
        }
    }

    final PairState.Life life() {
        if (step == Step.HIGH) return PairState.Life.HIGH;
        if (round == 2 && step != Step.RESTART) return PairState.Life.RECOVERED;
        return step.compareTo(Step.DEATH) >= 0 ? PairState.Life.RESPAWNED : PairState.Life.INITIAL;
    }

    final Path marker(String actor, Step stage) {
        return directory.resolve(round + "-" + actor + "-" + stage + ".txt");
    }

    final boolean observed(String actor, Step stage) {
        return Files.isRegularFile(marker(actor, stage));
    }

    final void record(String detail) throws IOException {
        MiteNewEra.LOG.info("Pair {} {} {} {}", round, role, step, detail);
        Files.write(marker(role, step), detail.getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE_NEW);
    }

    final void fail(Throwable error) {
        finished = true;
        MiteNewEra.LOG.error("Pair test failed at " + step, error);
        try {
            Files.write(directory.resolve(role + ".fail"), (step + " " + error).getBytes(StandardCharsets.UTF_8));
        } catch (IOException problem) {
            throw new IllegalStateException(problem);
        }
    }
}
