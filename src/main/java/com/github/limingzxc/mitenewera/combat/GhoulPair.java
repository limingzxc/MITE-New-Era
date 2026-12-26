package com.github.limingzxc.mitenewera.combat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.Collections;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.potion.Potion;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldType;

import com.github.limingzxc.mitenewera.MiteNewEra;
import com.github.limingzxc.mitenewera.entity.Ghoul;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostRuleTestRunner;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.github.limingzxc.mitenewera.testing.HostTestReportWriter;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent.Phase;
import cpw.mods.fml.common.gameevent.TickEvent.PlayerTickEvent;
import cpw.mods.fml.common.gameevent.TickEvent.ServerTickEvent;

/** Local two-client test only. Markers coordinate observations, never carry entity state to clients. */
public abstract class GhoulPair {

    protected final String role = System.getProperty("mitenewera.ghoulRole");
    protected final Path dir = Paths.get(System.getProperty("mitenewera.pairDir"));
    protected final int port = Integer.getInteger("mitenewera.pairPort", 0);
    protected final int round = Files.isRegularFile(dir.resolve("round1.ok")) ? 2 : 1;
    protected int ticks;
    protected boolean done;

    protected GhoulPair() {
        if (!Boolean.getBoolean("mitenewera.enableHostTests")
            || !"ghoul".equals(System.getProperty("mitenewera.pairScenario"))
            || !dir.resolve(role)
                .equals(
                    Paths.get("")
                        .toAbsolutePath())
            || !dir.getParent()
                .endsWith(Paths.get("build", "pair"))
            || !dir.getFileName()
                .toString()
                .matches("[0-9]{8}T[0-9]{6}[.][0-9]{6}Z")
            || port <= 0) throw new IllegalStateException("Expected isolated ghoul test directory");
    }

    protected boolean seen(String actor, String step) {
        return Files.isRegularFile(dir.resolve(round + "-" + actor + "-" + step));
    }

    protected void record(String step, String value) throws IOException {
        MiteNewEra.LOG.info("G03-01 {} {} {} {}", round, role, step, value);
        Files.write(
            dir.resolve(round + "-" + role + "-" + step),
            value.getBytes(StandardCharsets.UTF_8),
            StandardOpenOption.CREATE_NEW);
    }

    protected void fail(Throwable failure) {
        done = true;
        MiteNewEra.LOG.error("G03-01 pair failure", failure);
        try {
            Files.write(
                dir.resolve(role + ".fail"),
                failure.toString()
                    .getBytes(StandardCharsets.UTF_8));
        } catch (IOException error) {
            throw new IllegalStateException(error);
        }
    }

    public static void registerServer() {
        if ("server".equals(System.getProperty("mitenewera.ghoulRole"))) {
            FMLCommonHandler.instance()
                .bus()
                .register(new Server());
        }
    }

    public static final class Server extends GhoulPair implements HostRuleCheck {

        private final MinecraftServer server = MinecraftServer.getServer();
        private final WorldServer world = server.worldServerForDimension(0);
        private Ghoul ghoul;
        private EntityPlayerMP original;
        private EntityPlayerMP observer;
        private int effectTicks;
        private boolean hit;
        private boolean released;

        private Server() {
            if (!server.isDedicatedServer() || !"pair-world".equals(server.getFolderName())
                || !"127.0.0.1".equals(server.getHostname())
                || server.getPort() != port
                || world.getWorldInfo()
                    .getTerrainType() != WorldType.FLAT) {
                throw new IllegalStateException("Loopback flat test server required");
            }
        }

        // 1.7.10 may process multiple player updates in a server tick. Count actual potion updates.
        @SubscribeEvent
        public void playerTick(PlayerTickEvent event) {
            if (done || round != 1 || !released || !"MNEA".equals(event.player.getCommandSenderName())) return;
            try {
                if (!hit) {
                    if (event.player.getHealth() == 6) return;
                    GhoulHostCheck.require(
                        event.phase == Phase.START && ghoul.getAttackTarget() == event.player
                            && event.player.getHealth() == 1,
                        "Wrong AI hit");
                    hit = true;
                    event.player.capabilities.disableDamage = true;
                    GhoulHostCheck.expectSlow(event.player, 50);
                    record("hit", "A 6 -> 1, amplifier 5, duration 50, server tick " + ticks);
                }
                if (event.phase == Phase.END) effectTicks++;
                GhoulHostCheck.expectSlow(event.player, Math.max(0, 50 - effectTicks));
                GhoulHostCheck.require(event.player.getHealth() == 1, "Repeated hit or regeneration");
                if (effectTicks == 50 && event.phase == Phase.END)
                    record("expired", "50 player updates, server tick " + ticks);
            } catch (Exception | AssertionError | LinkageError error) {
                fail(error);
                server.initiateShutdown();
            }
        }

        @SubscribeEvent
        public void tick(ServerTickEvent event) {
            if (done || event.phase != Phase.END) return;
            try {
                if (++ticks > 3600) throw new AssertionError("Timeout at release=" + released + " hit=" + hit);
                if (seen(role, "exit")) {
                    if (server.getConfigurationManager()
                        .getCurrentPlayerCount() == 0) finish();
                    return;
                }
                EntityPlayerMP a = server.getConfigurationManager()
                    .func_152612_a("MNEA");
                EntityPlayerMP b = server.getConfigurationManager()
                    .func_152612_a("MNEB");
                if (ghoul == null) {
                    if (a != null && b != null && b.ticksExisted >= 65) prepare(a, b);
                    return;
                }
                GhoulHostCheck.require(
                    b == observer && b.getHealth() == 6 && !b.isPotionActive(Potion.moveSlowdown),
                    "Observer disconnected or affected");
                GhoulHostCheck.require(
                    ghoul.isEntityAlive() && ghoul.getHealth() == 13 && world.loadedEntityList.contains(ghoul),
                    "Lost ghoul");
                if (a == null) {
                    GhoulHostCheck
                        .require(hit && seen("A", "leave") && effectTicks < 50, "Expected logout with active slowness");
                    if (!seen(role, "offline"))
                        record("offline", "B online, A absent, remaining=" + (50 - effectTicks));
                    return;
                }
                advance(a, b);
            } catch (Exception | AssertionError | LinkageError error) {
                fail(error);
                server.initiateShutdown();
            }
        }

        private void prepare(EntityPlayerMP a, EntityPlayerMP b) throws IOException {
            original = a;
            observer = b;
            world.difficultySetting = EnumDifficulty.NORMAL;
            world.getGameRules()
                .setOrCreateGameRule("naturalRegeneration", "false");
            a.capabilities.disableDamage = b.capabilities.disableDamage = true;
            a.playerNetServerHandler.setPlayerLocation(8.5, 4, 3.5, 0, 8);
            b.playerNetServerHandler.setPlayerLocation(5.5, 4, 4.5, -37, 8);
            if (round == 1) {
                a.setHealth(6);
                b.setHealth(6);
                ghoul = GhoulHostCheck.create(world);
                ghoul.func_110163_bv();
                ghoul.setHealth(13);
                ghoul.rotationYaw = ghoul.rotationYawHead = ghoul.renderYawOffset = 180;
                enclose();
                GhoulHostCheck.require(world.spawnEntityInWorld(ghoul), "Spawn failed");
            } else {
                GhoulHostCheck.require(a.getHealth() == 1 && b.getHealth() == 6, "Saved player health changed");
                GhoulHostCheck.expectSlow(a, 0);
                GhoulHostCheck.expectSlow(b, 0);
                world.getChunkFromBlockCoords(8, 8);
                for (Object entity : world.loadedEntityList) {
                    if (!(entity instanceof Ghoul)) continue;
                    GhoulHostCheck.require(ghoul == null, "Duplicate ghoul on reload");
                    ghoul = (Ghoul) entity;
                }
                GhoulHostCheck.require(
                    ghoul != null && ghoul.isNoDespawnRequired()
                        && ghoul.getHealth() == 13
                        && ghoul.getUniqueID()
                            .toString()
                            .equals(
                                new String(Files.readAllBytes(dir.resolve("1-server-ready")), StandardCharsets.UTF_8)),
                    "Missing or changed ghoul after server restart");
            }
            record(
                "ready",
                ghoul.getUniqueID()
                    .toString());
        }

        private void enclose() {
            world.setBlock(8, 4, 7, Blocks.fence);
            world.setBlock(8, 4, 9, Blocks.fence);
            world.setBlock(7, 4, 8, Blocks.fence);
            world.setBlock(9, 4, 8, Blocks.fence);
        }

        private void advance(EntityPlayerMP a, EntityPlayerMP b) throws IOException {
            if (!both("visible")) return;
            if (round == 2) {
                GhoulHostCheck.expectSlow(a, 0);
                record("exit", "Reloaded both clients");
            } else if (!released) {
                a.capabilities.disableDamage = false;
                world.setBlockToAir(8, 4, 7);
                released = true;
            } else if (hit && !seen(role, "reset")) {
                ghoul.setAttackTarget(null);
                ghoul.getNavigator()
                    .clearPathEntity();
                ghoul.setPositionAndUpdate(8.5, 4, 8.5);
                enclose();
                record("reset", "Prevent a second swing");
            } else if (seen(role, "offline") && !seen(role, "rejoined")) {
                GhoulHostCheck.require(
                    a != original && a.getUniqueID()
                        .equals(original.getUniqueID()) && a.getHealth() == 1 && effectTicks < 50,
                    "Missing player state on reconnect");
                GhoulHostCheck.expectSlow(a, 50 - effectTicks);
                record("rejoined", "A id=" + a.getEntityId() + " hp=1 remaining=" + (50 - effectTicks));
            } else if (effectTicks >= 50 && both("expired") && seen(role, "rejoined") && seen("A", "renderedAgain")) {
                record("exit", "Reconnected, effect expired");
            }
        }

        private boolean both(String step) {
            return seen("A", step) && seen("B", step);
        }

        @Override
        public String id() {
            return round == 1 ? "G03-01-ghoul-pair" : "G03-01-ghoul-restart";
        }

        @Override
        public void verify(HostTestContext context) {
            GhoulHostCheck.require(
                both("visible") && both("logout")
                    && (round == 2 || both("expired") && seen("A", "slow")
                        && seen(role, "expired")
                        && seen(role, "offline")
                        && seen(role, "rejoined")
                        && seen("A", "resumed")
                        && seen("A", "renderedAgain")),
                "Missing paired observations");
        }

        private void finish() throws IOException {
            HostRuleTestRunner.Report report = HostRuleTestRunner.runChecks(Collections.singletonList(this), null);
            HostTestReportWriter.write(dir.resolve("pair" + round + ".xml"), report);
            GhoulHostCheck.require(report.getPassed() == 1, "Pair observations failed");
            Files.createFile(dir.resolve("round" + round + ".ok"));
            done = true;
            server.initiateShutdown();
        }
    }
}
