package com.github.limingzxc.mitenewera.trial.client;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGameOver;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ScreenShotHelper;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;

import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;

import com.github.limingzxc.mitenewera.MiteNewEra;
import com.github.limingzxc.mitenewera.client.crafting.TrialWorkbenchGui;
import com.github.limingzxc.mitenewera.client.kiln.KilnGui;
import com.github.limingzxc.mitenewera.crafting.trial.TrialContainer;
import com.github.limingzxc.mitenewera.item.damage.CopperPickaxeItem;
import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.production.kiln.KilnContainer;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostRuleTestRunner;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.github.limingzxc.mitenewera.testing.HostTestReportWriter;
import com.github.limingzxc.mitenewera.trial.CampPlaythrough;
import com.github.limingzxc.mitenewera.trial.CopperOre;
import com.github.limingzxc.mitenewera.trial.TrialCamp;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent.ClientTickEvent;
import cpw.mods.fml.common.gameevent.TickEvent.Phase;
import cpw.mods.fml.common.gameevent.TickEvent.PlayerTickEvent;

/** Only the isolated camp smoke run installs this driver. No keyboard automation or remote commands. */
public final class CampRoundTrip implements HostRuleCheck {

    private enum Stage {
        LOGIN,
        PLAY,
        FIGHT,
        RESPAWN,
        SAVE,
        REOPEN,
        RECOVER,
        PASS,
        FINISHED
    }

    private final Path report = Paths.get(System.getProperty("mitenewera.campSmokeReport"));
    private final CampPlaythrough play = new CampPlaythrough();
    private volatile Stage stage = Stage.LOGIN;
    private volatile Throwable failure;
    private volatile boolean appleSynced;
    private volatile boolean workbenchSeen;
    private volatile boolean sticksSeen;
    private boolean checkedCopperGuide;
    private volatile KilnLoad kilnLoad;
    private boolean kilnLoaded;
    private boolean kilnSeen;
    private boolean kilnCollected;
    private int lastWindow;
    private volatile int orders;
    private int deathScreenTicks;
    private int clientTicks;
    private int ready;
    private int fightTicks;
    private EntityPlayerMP original;
    private EntityZombie opponent;
    private boolean killedByOpponent;
    private int damage;
    private boolean requestedRespawn;
    private final GuiScreen spectator = new GuiScreen() {

        @Override
        public boolean doesGuiPauseGame() {
            return false;
        }
    };

    @SubscribeEvent
    public void afterGuide(GuiScreenEvent.DrawScreenEvent.Post event) {
        if (stage != Stage.PLAY || !(event.gui instanceof TrialWorkbenchGui)) return;
        TrialWorkbenchGui screen = (TrialWorkbenchGui) event.gui;
        if (!"copper_bench".equals(((TrialContainer) screen.inventorySlots).benchId())) return;
        checkedCopperGuide = true;
        if (!GL11.glIsEnabled(GL11.GL_ALPHA_TEST)) {
            failure = new AssertionError("Copper guide left alpha testing disabled before tutorial text");
        }
    }

    @SubscribeEvent
    public void death(LivingDeathEvent event) {
        if (stage == Stage.FIGHT && event.entityLiving == original && event.source.getEntity() == opponent) {
            killedByOpponent = true;
        }
    }

    @SubscribeEvent
    public void server(PlayerTickEvent event) {
        if (event.phase != Phase.END || !(event.player instanceof EntityPlayerMP) || failure != null) return;
        EntityPlayerMP player = (EntityPlayerMP) event.player;
        if (!TrialCamp.FOLDER.equals(player.mcServer.getFolderName())) return;
        try {
            switch (stage) {
                case PLAY:
                    if (!play.advance(player)) {
                        if (kilnLoad == null && player.openContainer instanceof KilnContainer) {
                            kilnLoad = new KilnLoad(player.openContainer);
                        }
                        return;
                    }
                    if (!appleSynced) throw new AssertionError("Client did not observe apple intake");
                    if (!workbenchSeen || orders != 8 || !sticksSeen)
                        throw new AssertionError("Missing client craft or progress");
                    damage = checkChest(player);
                    original = player;
                    if (damage != 250 || PlayerStateModule.get(player)
                        .getRawXp() != 0) {
                        throw new AssertionError("Unexpected wear or XP before fight");
                    }
                    player.playerNetServerHandler.setPlayerLocation(10.5, 4, 3.5, 90, 0);
                    if (player.getHeldItem() != null) throw new AssertionError("Need an empty hand at the lamp");
                    player.theItemInWorldManager
                        .activateBlockOrUseItem(player, player.worldObj, null, 12, 5, 3, 4, 0, .5F, .5F);
                    List<EntityZombie> enemies = player.worldObj
                        .getEntitiesWithinAABB(EntityZombie.class, AxisAlignedBB.getBoundingBox(6, 3, 0, 13, 8, 7));
                    if (enemies.size() != 1) throw new AssertionError("Expected one zombie in the yard");
                    opponent = enemies.get(0);
                    float before = opponent.getHealth();
                    player.attackTargetEntityWithCurrentItem(opponent);
                    if (opponent.getHealth() >= before) throw new AssertionError("Player did not hit the zombie");
                    MiteNewEra.LOG.info("Camp unarmed hit: zombie health {} -> {}", before, opponent.getHealth());
                    stage = Stage.FIGHT;
                    break;
                case FIGHT:
                    if (++fightTicks > 400) throw new AssertionError("Zombie encounter did not result in death");
                    if (player.getHealth() <= 0) {
                        if (!killedByOpponent) throw new AssertionError("Unexpected cause of death");
                        stage = Stage.RESPAWN;
                    }
                    break;
                case RESPAWN:
                    if (player == original) return;
                    if (!player.isEntityAlive() || player.getMaxHealth() != 6
                        || player.getDistanceSq(0.5, 4, 4.5) > 9
                        || PlayerStateModule.get(player)
                            .getRawXp() != -20
                        || checkChest(player) != damage) throw new AssertionError("Invalid camp respawn");
                    MiteNewEra.LOG.info("Camp zombie death and respawn: 0 -> -20 XP");
                    original = null;
                    opponent = null;
                    stage = Stage.SAVE;
                    break;
                case REOPEN:
                    if (!player.isEntityAlive() || player.getMaxHealth() != 6
                        || checkChest(player) != damage
                        || PlayerStateModule.get(player)
                            .getRawXp() != -20
                        || PlayerStateModule.getOrCreate(player)
                            .getSatiation() != PlayerState.INITIAL_CAPACITY) {
                        throw new AssertionError("Camp save or player state did not round-trip");
                    }
                    MiteNewEra.LOG.info("Camp reloaded with -20 XP and {} wear", damage);
                    stage = Stage.RECOVER;
                    break;
                case RECOVER:
                    if (!play.advance(player)) return;
                    if (checkChest(player) != 500) throw new AssertionError("Lost second harvest wear");
                    stage = Stage.PASS;
                    break;
                default:
                    break;
            }
        } catch (Exception | AssertionError | LinkageError problem) {
            failure = problem;
        }
    }

    private static int checkChest(EntityPlayerMP player) {
        TileEntityChest box = (TileEntityChest) player.worldObj.getTileEntity(-2, 4, 0);
        ItemStack tool = box.getStackInSlot(26);
        if (box.getStackInSlot(0) != null || tool == null
            || !(tool.getItem() instanceof CopperPickaxeItem)
            || tool.stackSize != 1
            || tool.getItemDamage() <= 0) throw new AssertionError("Lost tool or refilled chest");
        return tool.getItemDamage();
    }

    @SubscribeEvent
    public void client(ClientTickEvent event) {
        if (event.phase != Phase.END || stage == Stage.FINISHED) return;
        Minecraft mc = Minecraft.getMinecraft();
        mc.gameSettings.pauseOnLostFocus = false;
        if (clientTicks == 0) Display.setTitle("MITE New Era | Automated playthrough | 自动测试中，请等待窗口自行关闭");
        if (++clientTicks > 7000) failure = new AssertionError("Camp timeout at " + stage);
        if (failure != null) {
            finish(mc);
            return;
        }
        if (mc.thePlayer == null || mc.theWorld == null) return;
        PlayerState state = PlayerStateModule.get(mc.thePlayer);
        if (stage == Stage.PASS && state != null && state.getRawXp() == -20) {
            finish(mc);
            return;
        }
        // A server-side close returns focus to the game. Keep ordinary desktop clicks out of the test world.
        if ((stage == Stage.PLAY || stage == Stage.RECOVER) && mc.currentScreen == null) {
            mc.displayGuiScreen(spectator);
        }
        if (stage == Stage.PLAY && mc.currentScreen instanceof KilnGui
            && mc.thePlayer.openContainer instanceof KilnContainer) {
            operateKiln(mc, (KilnContainer) mc.thePlayer.openContainer);
        }
        if (stage == Stage.PLAY && mc.currentScreen instanceof TrialWorkbenchGui
            && mc.thePlayer.openContainer instanceof TrialContainer) {
            TrialContainer bench = (TrialContainer) mc.thePlayer.openContainer;
            ItemStack preview = bench.getSlot(0)
                .getStack();
            if (lastWindow != bench.windowId && preview != null && bench.period() > 0 && !bench.running()) {
                lastWindow = bench.windowId;
                orders++;
                int held = orders == 1 ? find(bench, 10, Items.coal) : -1;
                if (orders == 1 && held < 0) {
                    failure = new AssertionError("Need spare coal for the carried-stack crafting check");
                    return;
                }
                if (held >= 0) mc.playerController.windowClick(bench.windowId, held, 0, 0, mc.thePlayer);
                mc.playerController.windowClick(bench.windowId, 0, 0, 0, mc.thePlayer);
                if (held >= 0) mc.playerController.windowClick(bench.windowId, held, 0, 0, mc.thePlayer);
            }
            if (!sticksSeen && orders == 6
                && preview != null
                && preview.getItem() == Items.stick
                && preview.stackSize == 4
                && "trial_station".equals(bench.benchId())
                && bench.period() == 50
                && bench.elapsed() > 25
                && bench.running()) {
                ScreenShotHelper.saveScreenshot(
                    mc.mcDataDir,
                    TrialCamp.FOLDER + "-sticks.png",
                    mc.displayWidth,
                    mc.displayHeight,
                    mc.getFramebuffer());
                sticksSeen = true;
            }
            if (!workbenchSeen && "copper_bench".equals(bench.benchId())
                && bench.period() > 0
                && bench.elapsed() > bench.period() / 2) {
                ScreenShotHelper.saveScreenshot(
                    mc.mcDataDir,
                    TrialCamp.FOLDER + "-bench.png",
                    mc.displayWidth,
                    mc.displayHeight,
                    mc.getFramebuffer());
                workbenchSeen = true;
            }
        }
        if (stage == Stage.LOGIN && state != null
            && state.getSatiation() == 1
            && state.getNutrition() == 2
            && mc.currentScreen == null
            && ++ready >= 50) {
            if (mc.thePlayer.getMaxHealth() != 6) failure = new AssertionError("Expected three hearts at login");
            ScreenShotHelper.saveScreenshot(
                mc.mcDataDir,
                TrialCamp.FOLDER + ".png",
                mc.displayWidth,
                mc.displayHeight,
                mc.getFramebuffer());
            stage = Stage.PLAY;
            mc.displayGuiScreen(spectator);
        } else if (stage == Stage.PLAY && state != null && state.getSatiation() == 3 && state.getNutrition() == 3) {
            appleSynced = true;
        } else if (stage == Stage.RESPAWN && mc.currentScreen instanceof GuiGameOver && !requestedRespawn) {
            if (++deathScreenTicks < 22) return;
            ScreenShotHelper.saveScreenshot(
                mc.mcDataDir,
                TrialCamp.FOLDER + "-death.png",
                mc.displayWidth,
                mc.displayHeight,
                mc.getFramebuffer());
            requestedRespawn = true;
            mc.thePlayer.respawnPlayer();
            mc.displayGuiScreen(null);
        } else if (stage == Stage.RESPAWN && mc.currentScreen == spectator) {
            mc.displayGuiScreen(null);
        } else if (stage == Stage.SAVE && mc.thePlayer.isEntityAlive() && state != null && state.getRawXp() == -20) {
            mc.theWorld.sendQuittingDisconnectingPacket();
            mc.loadWorld(null);
            mc.displayGuiScreen(new GuiMainMenu());
            stage = Stage.REOPEN;
            mc.launchIntegratedServer(TrialCamp.FOLDER, "Copper Camp", null);
        }
    }

    private static int find(Container container, int first, Item item) {
        for (int i = first; i < container.inventorySlots.size(); i++) {
            ItemStack stack = container.getSlot(i)
                .getStack();
            if (stack != null && stack.getItem() == item) return i;
        }
        return -1;
    }

    // The server swaps the ore into a hotbar slot just before opening the kiln. The client may still see
    // the previous inventory. Publish only the first window's slot numbers, never its mutable stacks.
    private static final class KilnLoad {

        final int window;
        final int ore;
        final int coal;

        KilnLoad(Container kiln) {
            window = kiln.windowId;
            ore = find(kiln, 3, Item.getItemFromBlock(CopperOre.BLOCK));
            coal = find(kiln, 3, Items.coal);
            if (ore < 0 || coal < 0 || !suppliesReady(kiln)) throw new AssertionError("Missing four ore or four coal");
            MiteNewEra.LOG.info("Camp kiln opened window {} with ore slot {} and coal slot {}", window, ore, coal);
        }

        boolean suppliesReady(Container kiln) {
            return kiln.windowId == window && matches(kiln, ore, new ItemStack(CopperOre.BLOCK, 4))
                && matches(kiln, coal, new ItemStack(Items.coal, 4));
        }

        static boolean matches(Container kiln, int slot, ItemStack expected) {
            return ItemStack.areItemStacksEqual(
                kiln.getSlot(slot)
                    .getStack(),
                expected);
        }
    }

    private void operateKiln(Minecraft mc, KilnContainer kiln) {
        if (!kilnLoaded) {
            KilnLoad load = kilnLoad;
            if (load == null || !load.suppliesReady(kiln)
                || !kiln.canInteractWith(mc.thePlayer)
                || mc.thePlayer.inventory.getItemStack() != null
                || !KilnLoad.matches(kiln, 0, null)
                || !KilnLoad.matches(kiln, 1, null)
                || !KilnLoad.matches(kiln, 2, null)) return;
            MiteNewEra.LOG.info("Camp kiln client matched window {} and both supply stacks", kiln.windowId);
            mc.playerController.windowClick(kiln.windowId, load.ore, 0, 1, mc.thePlayer);
            if (!KilnLoad.matches(kiln, 0, new ItemStack(CopperOre.BLOCK, 4))
                || !KilnLoad.matches(kiln, load.ore, null)) {
                failure = new AssertionError("Client did not shift four ore into the kiln");
                return;
            }
            mc.playerController.windowClick(kiln.windowId, load.coal, 0, 0, mc.thePlayer);
            mc.playerController.windowClick(kiln.windowId, 1, 1, 0, mc.thePlayer);
            mc.playerController.windowClick(kiln.windowId, load.coal, 0, 0, mc.thePlayer);
            if (!KilnLoad.matches(kiln, 1, new ItemStack(Items.coal))
                || !KilnLoad.matches(kiln, load.coal, new ItemStack(Items.coal, 3))
                || mc.thePlayer.inventory.getItemStack() != null) {
                failure = new AssertionError("Client did not load one coal and return three");
                return;
            }
            MiteNewEra.LOG.info("Camp kiln predicted four ore and one coal, awaiting server progress");
            kilnLoaded = true;
        } else if (!kilnSeen && kiln.flameHeight() > 0
            && kiln.arrowWidth() >= 10
            && kiln.getSlot(0)
                .getHasStack()) {
                    MiteNewEra.LOG.info("Camp kiln received server progress in window {}", kiln.windowId);
                    ScreenShotHelper.saveScreenshot(
                        mc.mcDataDir,
                        TrialCamp.FOLDER + "-kiln.png",
                        mc.displayWidth,
                        mc.displayHeight,
                        mc.getFramebuffer());
                    kilnSeen = true;
                    mc.thePlayer.closeScreen();
                } else
            if (kilnSeen && !kilnCollected
                && kiln.getSlot(2)
                    .getHasStack()
                && kiln.getSlot(2)
                    .getStack().stackSize == 4) {
                        int empty = 3;
                        while (empty < 39 && kiln.getSlot(empty)
                            .getHasStack()) empty++;
                        if (empty == 39 || mc.thePlayer.inventory.getItemStack() != null) {
                            failure = new AssertionError("Need a free inventory slot and cursor for kiln output");
                            return;
                        }
                        // Right clicks take 2 of 4, then 1 of 2 with ingots already on the cursor.
                        mc.playerController.windowClick(kiln.windowId, 2, 1, 0, mc.thePlayer);
                        mc.playerController.windowClick(kiln.windowId, 2, 1, 0, mc.thePlayer);
                        ItemStack carried = mc.thePlayer.inventory.getItemStack();
                        if (carried == null || carried.stackSize != 3
                            || !kiln.getSlot(2)
                                .getHasStack()
                            || kiln.getSlot(2)
                                .getStack().stackSize != 1) {
                            failure = new AssertionError("Client failed to split the second kiln pickup");
                            return;
                        }
                        mc.playerController.windowClick(kiln.windowId, empty, 0, 0, mc.thePlayer);
                        mc.playerController.windowClick(kiln.windowId, 2, 0, 1, mc.thePlayer);
                        kilnCollected = true;
                        mc.thePlayer.closeScreen();
                    }
    }

    private void finish(Minecraft mc) {
        HostRuleCheck sticks = new HostRuleCheck() {

            @Override
            public String id() {
                return "C06-02-camp-sticks";
            }

            @Override
            public void verify(HostTestContext context) {
                if (failure != null || !sticksSeen || orders != 8 || stage != Stage.PASS)
                    throw new AssertionError("Missing stick order or post-reload supply check", failure);
            }
        };
        HostRuleTestRunner.Report result = HostRuleTestRunner.runChecks(Arrays.asList(this, sticks), null);
        if (failure != null) MiteNewEra.LOG.error("Camp failed at " + stage, failure);
        stage = Stage.FINISHED;
        try {
            HostTestReportWriter.write(report, result);
        } catch (IOException problem) {
            throw new IllegalStateException(problem);
        } finally {
            mc.shutdown();
        }
    }

    @Override
    public String id() {
        return "C06-01-camp-roundtrip";
    }

    @Override
    public void verify(HostTestContext context) {
        if (failure != null) throw new AssertionError("Playthrough failed at " + stage, failure);
        if (stage != Stage.PASS || !requestedRespawn || !kilnSeen || !kilnCollected || !checkedCopperGuide)
            throw new AssertionError("Incomplete round trip");
    }
}
