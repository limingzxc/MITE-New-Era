package com.github.limingzxc.mitenewera.testing.pair;

import java.io.IOException;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiDisconnected;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.network.play.client.C0BPacketEntityAction;
import net.minecraft.util.Vec3;

import com.github.limingzxc.mitenewera.player.PlayerStateModule;

import cpw.mods.fml.client.FMLClientHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent.ClientTickEvent;
import cpw.mods.fml.common.gameevent.TickEvent.Phase;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** B06-03, B07-03 and B05-03. Observe production snapshots before and after A reconnects. */
@SideOnly(Side.CLIENT)
public final class JumpSyncPairClient extends PairSession {

    private final boolean a = "A".equals(role);
    private boolean connecting;
    private EntityPlayer original;
    private int ticks;
    private boolean jumped;
    private boolean airborne;
    private boolean charged;
    private int observerProtein;
    private int updates;
    private int stageStart;
    private int steadyMovement;
    private boolean directSprintRequested;
    private float rowCost;
    private boolean boarding;

    public JumpSyncPairClient() {
        if (round != 1 || (!a && !"B".equals(role)) || !foodSession()) {
            throw new IllegalStateException("Expected a fresh food sync test client");
        }
    }

    @SubscribeEvent
    public void tick(ClientTickEvent event) {
        if (finished || event.phase != Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        try {
            advance(mc);
        } catch (Exception | AssertionError | LinkageError failure) {
            if (energySync() && a) runKeys(mc, false);
            fail(failure);
            mc.shutdown();
        }
    }

    private void advance(Minecraft mc) throws IOException {
        EntityPlayer player = mc.thePlayer;
        if (++ticks > 1200 || mc.currentScreen instanceof GuiDisconnected) {
            if (placementSync() && player != null) throw new AssertionError(PlacementPair.describe(player, a));
            String status = poisonSync() && player != null ? PoisonPair.describe(player) : "";
            throw new AssertionError(mc.currentScreen + " " + status + " " + PairState.describe(player));
        }
        if (!connecting && mc.currentScreen instanceof GuiMainMenu) {
            if (step == Step.RELOAD && !observed("server", step)) return;
            connecting = true;
            FMLClientHandler handler = FMLClientHandler.instance();
            handler.setupServerList();
            handler.connectToServer(mc.currentScreen, new ServerData("pair", "127.0.0.1:" + port));
            return;
        }
        if (player == null) return;
        if (original != null && !a && original != player) throw new AssertionError("B left the session");
        if (energySync()) {
            observeEnergy(mc, player);
            return;
        }
        if (rowingSync()) {
            observeRowing(mc, player);
            return;
        }
        if (foodUse()) {
            observeFood(mc, player);
            return;
        }
        if (miningSync()) {
            observeMining(mc, player);
            return;
        }
        if (placementSync()) {
            observePlacement(mc, player);
            return;
        }
        if (poisonSync()) {
            observePoison(mc, player);
            return;
        }
        if (coldWater()) {
            observeWater(mc, player);
            return;
        }
        if (step == Step.LOGIN || (a && step == Step.RELOAD)) {
            if (!observed("server", step) || !player.onGround || !JumpSyncPairServer.seeded(player, a)) return;
            if (step == Step.LOGIN) {
                JumpSyncPairServer.requireCharge(player, a, false);
                original = player;
                done(player, Step.JUMP);
            } else {
                if (player == original) throw new AssertionError("Expected a new client A");
                JumpSyncPairServer.requireCharge(player, true, true);
                done(player, Step.EXIT);
            }
            return;
        }
        boolean current = JumpSyncPairServer.charged(player, a);
        if (current && !jumped || charged && !current) throw new AssertionError("Invalid jump transition");
        charged = current;
        if (!observed("server", step)) return;
        switch (step) {
            case JUMP:
                if (a) {
                    if (!jumped) {
                        if (!player.onGround) return;
                        if (player.isSprinting()) throw new AssertionError("Expected a stationary jump");
                        mc.thePlayer.jump();
                        jumped = true;
                        return;
                    }
                    if (!player.onGround) airborne = true;
                    if (!airborne || !player.onGround || !charged) return;
                } else {
                    int protein = PlayerStateModule.get(player)
                        .getProtein();
                    if (observerProtein == 0) observerProtein = protein;
                    if (!observed("A", step) || protein >= observerProtein) return;
                }
                done(player, Step.LOGOUT);
                break;
            case LOGOUT:
                done(player, Step.RELOAD);
                if (a) {
                    disconnect(mc);
                    connecting = false;
                }
                break;
            case RELOAD:
                done(player, Step.EXIT);
                break;
            case EXIT:
                record(PairState.describe(player));
                finished = true;
                disconnect(mc);
                mc.shutdown();
                break;
            default:
                throw new IllegalStateException(step.name());
        }
    }

    private void observeEnergy(Minecraft mc, EntityPlayer player) throws IOException {
        if (original != null && original != player && (!a || step != Step.RELOAD))
            throw new AssertionError(EnergyPair.describe(player));
        if (a && (step == Step.LOGOUT || step == Step.RELOAD || step == Step.EXIT)) runKeys(mc, false);
        if (!observed("server", step)) return;
        if (step == Step.EXIT) {
            if (a) runKeys(mc, false);
            record(EnergyPair.describe(player));
            finished = true;
            disconnect(mc);
            mc.shutdown();
            return;
        }
        if (a && step != Step.LOGIN && step != Step.LOGOUT && step != Step.RELOAD && step != Step.EXIT) {
            runKeys(mc, true);
            if (ticks > 160 || player.posZ >= 44) throw new AssertionError(EnergyPair.describe(player));
        }
        // The vanilla speed attribute and custom food snapshot may arrive in different ticks.
        if (!player.onGround || !EnergyPair.matches(player, a, step)) {
            steadyMovement = 0;
            return;
        }
        boolean needsMovement = step == Step.SPRINT || step == Step.DEPLETED || step == Step.RESTORED;
        if (a && needsMovement) {
            if (mc.thePlayer.movementInput.moveForward < .8F || player.posZ <= player.prevPosZ) {
                steadyMovement = 0;
                return;
            }
            if (++steadyMovement < 4) return;
        }
        if (a && step == Step.REPLAY_RETURN && !directSprintRequested) {
            mc.getNetHandler()
                .addToSendQueue(new C0BPacketEntityAction(player, 4));
            directSprintRequested = true;
        }
        original = player;
        record(EnergyPair.describe(player));
        Step completed = step;
        step = EnergyPair.next(step);
        steadyMovement = 0;
        ticks = 0;
        if (a && completed == Step.LOGOUT) {
            disconnect(mc);
            connecting = false;
        }
    }

    private static void runKeys(Minecraft mc, boolean pressed) {
        KeyBinding.setKeyBindState(mc.gameSettings.keyBindForward.getKeyCode(), pressed);
        KeyBinding.setKeyBindState(mc.gameSettings.keyBindSprint.getKeyCode(), pressed);
    }

    private void observePoison(Minecraft mc, EntityPlayer player) throws IOException {
        if (!a && original != null) PoisonPair.requireClear(player);
        if (!observed("server", step)) return;
        switch (step) {
            case LOGIN:
                if (!player.onGround || !JumpSyncPairServer.seeded(player, a) || player.getHealth() != 6) return;
                PoisonPair.requireClear(player);
                original = player;
                done(player, Step.POISON);
                break;
            case POISON:
                if (a && !PoisonPair.visible(player, 5)) return;
                done(player, Step.LOGOUT);
                break;
            case LOGOUT:
                if (a && !PoisonPair.visible(player, 5)) throw new AssertionError(PoisonPair.describe(player));
                done(player, Step.RELOAD);
                if (a) {
                    disconnect(mc);
                    connecting = false;
                }
                break;
            case RELOAD:
                if (a) {
                    if (player == original) throw new AssertionError("A did not reconnect");
                    if (!JumpSyncPairServer.seeded(player, true) || !PoisonPair.visible(player, 5)) return;
                } else if (!observed("A", step)) return;
                done(player, Step.HIGH);
                break;
            case HIGH:
                if (a && !PoisonPair.visible(player, 4)) return;
                done(player, Step.EXIT);
                break;
            case EXIT:
                if (a && !PoisonPair.visible(player, 4)) throw new AssertionError(PoisonPair.describe(player));
                record(PoisonPair.describe(player));
                finished = true;
                disconnect(mc);
                mc.shutdown();
                break;
            default:
                throw new IllegalStateException(step.name());
        }
    }

    private void observeWater(Minecraft mc, EntityPlayer player) throws IOException {
        if (step == Step.LOGIN || (a && step == Step.RELOAD)) {
            if (!observed("server", step) || !ColdWaterPair.ready(player, a)) return;
            if (step == Step.LOGIN) original = player;
            else if (player == original) throw new AssertionError("A did not reconnect");
        }
        int current = ColdWaterPair.check(player, a);
        if (current < updates) throw new AssertionError("Stale food snapshot");
        updates = current;
        if (!observed("server", step)) return;
        switch (step) {
            case LOGIN:
                if (updates >= ColdWaterPair.exchangeAt(a)) throw new AssertionError("Missing pre-exchange snapshot");
                done(player, Step.WATER);
                break;
            case WATER:
                if (updates < 40) return;
                done(player, Step.LOGOUT);
                break;
            case LOGOUT:
                stageStart = updates;
                done(player, Step.RELOAD);
                if (a) {
                    disconnect(mc);
                    connecting = false;
                }
                break;
            case RELOAD:
                if (updates <= stageStart || (!a && !observed("A", step))) return;
                done(player, Step.EXIT);
                break;
            case EXIT:
                record(PairState.describe(player));
                finished = true;
                disconnect(mc);
                mc.shutdown();
                break;
            default:
                throw new IllegalStateException(step.name());
        }
    }

    private void observeFood(Minecraft mc, EntityPlayer player) throws IOException {
        if (!a && original != null) FoodUsePair.require(player, false, false);
        if (!observed("server", step)) return;
        int key = mc.gameSettings.keyBindUseItem.getKeyCode();
        switch (step) {
            case LOGIN:
                if (!player.onGround
                    || !(seedUse() ? FoodUsePair.readyToPlant(player, a) : FoodUsePair.matches(player, a, false)))
                    return;
                original = player;
                done(player, seedUse() ? Step.PLANT : Step.TASTE);
                break;
            case PLANT:
                if (a) {
                    int x = FoodUsePair.X, y = FoodUsePair.Y, z = FoodUsePair.Z;
                    if (!FoodUsePair.readyToPlant(player, true) || !mc.playerController.onPlayerRightClick(
                        mc.thePlayer,
                        mc.theWorld,
                        player.getHeldItem(),
                        x,
                        y,
                        z,
                        1,
                        Vec3.createVectorHelper(x + .5, y + .9375, z + .5))) {
                        throw new AssertionError("Could not sow wheat");
                    }
                }
                if (!FoodUsePair.crop(mc.theWorld)) return;
                if (player.isUsingItem()) throw new AssertionError("Planting started a meal");
                FoodUsePair.require(player, a, false);
                done(player, Step.TASTE);
                break;
            case TASTE:
            case EAT:
                FoodUsePair.require(player, a, false);
                if (a) {
                    KeyBinding.setKeyBindState(key, true);
                    mc.playerController.sendUseItem(player, mc.theWorld, player.getHeldItem());
                    if (!player.isUsingItem()) throw new AssertionError("Client refused meal");
                }
                done(player, step == Step.TASTE ? Step.RELEASE : seedUse() ? Step.MEAL_END : Step.LOGOUT);
                break;
            case MEAL_END:
                if (a) {
                    KeyBinding.setKeyBindState(key, false);
                    if (player.isUsingItem()) mc.playerController.onStoppedUsingItem(player);
                }
                if (player.isUsingItem() || !FoodUsePair.matches(player, a, a)) return;
                done(player, Step.LOGOUT);
                break;
            case RELEASE:
                if (a) {
                    if (!player.isUsingItem()) throw new AssertionError("Use stopped before release");
                    KeyBinding.setKeyBindState(key, false);
                    mc.playerController.onStoppedUsingItem(player);
                    if (player.isUsingItem()) throw new AssertionError("Still eating");
                }
                FoodUsePair.require(player, a, false);
                done(player, Step.EAT);
                break;
            case LOGOUT:
                if (a) KeyBinding.setKeyBindState(key, false);
                if (player.isUsingItem() || !FoodUsePair.matches(player, a, a)) return;
                done(player, Step.RELOAD);
                if (a) {
                    disconnect(mc);
                    connecting = false;
                }
                break;
            case RELOAD:
                if (a && player == original) throw new AssertionError("A did not reconnect");
                if (!player.onGround || !FoodUsePair.matches(player, a, a)
                    || seedUse() && !FoodUsePair.crop(mc.theWorld)) return;
                done(player, Step.EXIT);
                break;
            case EXIT:
                FoodUsePair.require(player, a, a);
                record(FoodUsePair.describe(player));
                finished = true;
                disconnect(mc);
                mc.shutdown();
                break;
            default:
                throw new AssertionError(step);
        }
    }

    private void observeRowing(Minecraft mc, EntityPlayer player) throws IOException {
        if (!observed("server", step)) return;
        if (step == Step.LOGIN || step == Step.RELOAD) {
            if (!player.onGround || !JumpSyncPairServer.seeded(player, a)) return;
        }
        if (!a) RowingPair.requireCost(player, false, 0);
        int forward = mc.gameSettings.keyBindForward.getKeyCode();
        int back = mc.gameSettings.keyBindBack.getKeyCode();
        int sneak = mc.gameSettings.keyBindSneak.getKeyCode();
        switch (step) {
            case LOGIN:
                RowingPair.requireCost(player, a, 0);
                original = player;
                done(player, Step.BOARD);
                break;
            case BOARD:
                if (a && !boarding) {
                    for (Object entity : mc.theWorld
                        .getEntitiesWithinAABB(EntityBoat.class, player.boundingBox.expand(4, 2, 4))) {
                        if (!mc.playerController.interactWithEntitySendPacket(player, (EntityBoat) entity))
                            throw new AssertionError("Could not board");
                        boarding = true;
                        break;
                    }
                }
                if (a && !(player.ridingEntity instanceof EntityBoat)) return;
                RowingPair.requireCost(player, a, 0);
                done(player, Step.ROW_FORWARD);
                break;
            case ROW_FORWARD:
            case ROW_BACK:
                boolean first = step == Step.ROW_FORWARD;
                if (a) {
                    if (!(player.ridingEntity instanceof EntityBoat)) throw new AssertionError("Not riding");
                    if (!first) {
                        rowCost = RowingPair.cost(player, true);
                        if (!(rowCost > .1f)) throw new AssertionError("Forward charge missing");
                    }
                    KeyBinding.setKeyBindState(first ? forward : back, true);
                }
                done(player, first ? Step.COAST : Step.REST);
                break;
            case COAST:
            case REST:
                if (a) KeyBinding.setKeyBindState(step == Step.COAST ? forward : back, false);
                done(player, step == Step.COAST ? Step.ROW_BACK : Step.DISEMBARK);
                break;
            case DISEMBARK:
                if (a) {
                    float total = RowingPair.cost(player, true);
                    if (!(total > rowCost + .1f)) throw new AssertionError("Reverse charge missing");
                    rowCost = total;
                    KeyBinding.setKeyBindState(sneak, true);
                }
                done(player, Step.LOGOUT);
                break;
            case LOGOUT:
                if (a) KeyBinding.setKeyBindState(sneak, false);
                if (player.isRiding() || !player.onGround) return;
                if (a) {
                    float afterLanding = RowingPair.cost(player, true);
                    if (afterLanding < rowCost - .001f || afterLanding > rowCost + .016f)
                        throw new AssertionError("Unexpected landing cost " + afterLanding);
                    rowCost = afterLanding;
                }
                RowingPair.requireCost(player, a, rowCost);
                stageStart = PlayerStateModule.get(player)
                    .getProtein();
                done(player, Step.RELOAD);
                if (a) {
                    disconnect(mc);
                    connecting = false;
                }
                break;
            case RELOAD:
                if (a && player == original) throw new AssertionError("A did not reconnect");
                if (player.isRiding()) throw new AssertionError("Player still mounted");
                if ((!a && !observed("A", step)) || PlayerStateModule.get(player)
                    .getProtein() >= stageStart) return;
                RowingPair.requireCost(player, a, rowCost);
                done(player, Step.EXIT);
                break;
            case EXIT:
                RowingPair.requireCost(player, a, rowCost);
                record("rowCost=" + rowCost + " " + PairState.describe(player));
                finished = true;
                disconnect(mc);
                mc.shutdown();
                break;
            default:
                throw new AssertionError(step);
        }
    }

    private void observePlacement(Minecraft mc, EntityPlayer player) throws IOException {
        if (!observed("server", step)) return;
        switch (step) {
            case LOGIN:
                if (!player.onGround || !PlacementPair.ready(player, a)) return;
                original = player;
                done(player, Step.PLACE);
                break;
            case PLACE:
                int x = PlacementPair.x(a), y = PlacementPair.Y, z = PlacementPair.Z;
                if (!PlacementPair.ready(player, a) || !mc.playerController.onPlayerRightClick(
                    mc.thePlayer,
                    mc.theWorld,
                    player.getHeldItem(),
                    x,
                    y - 1,
                    z,
                    1,
                    Vec3.createVectorHelper(x + .5, y, z + .5)) || !PlacementPair.predicted(player, a)) {
                    throw new AssertionError("Missing local placement prediction " + PlacementPair.describe(player, a));
                }
                done(player, Step.SETTLE);
                break;
            case SETTLE:
                if (!PlacementPair.settled(player, a)) return;
                done(player, Step.LOGOUT);
                break;
            case LOGOUT:
                if (!PlacementPair.settled(player, a)) throw new AssertionError(PlacementPair.describe(player, a));
                stageStart = PlayerStateModule.get(player)
                    .getProtein();
                done(player, Step.RELOAD);
                if (a) {
                    disconnect(mc);
                    connecting = false;
                }
                break;
            case RELOAD:
                if (a && player == original) throw new AssertionError("A did not reconnect");
                if (!player.onGround || !PlacementPair.settled(player, a)
                    || !a && (!observed("A", step) || PlayerStateModule.get(player)
                        .getProtein() >= stageStart))
                    return;
                done(player, Step.EXIT);
                break;
            case EXIT:
                if (!PlacementPair.settled(player, a)) throw new AssertionError(PlacementPair.describe(player, a));
                record(PlacementPair.describe(player, a));
                finished = true;
                disconnect(mc);
                mc.shutdown();
                break;
            default:
                throw new AssertionError(step);
        }
    }

    private void observeMining(Minecraft mc, EntityPlayer player) throws IOException {
        if (!observed("server", step)) return;
        if ((step == Step.LOGIN || step == Step.RELOAD) && (!player.onGround || !JumpSyncPairServer.seeded(player, a)))
            return;
        boolean mined = copperSync() && (step == Step.LOGOUT || step == Step.RELOAD || step == Step.EXIT);
        // Block, slot and food updates can arrive separately. B can see the removal before the finish marker.
        if (!(step == Step.COPPER_FINISH && !a) && !MiningPair.matches(player, a, mined)) return;
        int paid = MiningPair.charges(player, a);
        if (!a && paid != 0) throw new AssertionError("Observer charged");
        switch (step) {
            case LOGIN:
                if (paid != 0) throw new AssertionError("Unexpected starting charge");
                original = player;
                done(player, Step.DIG);
                break;
            case DIG:
                if (a) mc.getNetHandler()
                    .addToSendQueue(new C07PacketPlayerDigging(0, MiningPair.X, MiningPair.Y, MiningPair.Z, 2));
                done(player, Step.HALT);
                break;
            case HALT:
                if (a) {
                    if (paid < 20) return;
                    mc.getNetHandler()
                        .addToSendQueue(new C07PacketPlayerDigging(1, MiningPair.X, MiningPair.Y, MiningPair.Z, 2));
                }
                done(player, copperSync() ? Step.COPPER_RETRY : Step.LOGOUT);
                break;
            case COPPER_RETRY:
                if (a) {
                    if (paid < 40) return;
                    stageStart = paid;
                    mc.getNetHandler()
                        .addToSendQueue(new C07PacketPlayerDigging(0, MiningPair.X, MiningPair.Y, MiningPair.Z, 2));
                }
                done(player, Step.COPPER_FINISH);
                break;
            case COPPER_FINISH:
                if (a) {
                    if (paid != stageStart + MiningPair.COPPER_UPDATES) return;
                    mc.getNetHandler()
                        .addToSendQueue(new C07PacketPlayerDigging(2, MiningPair.X, MiningPair.Y, MiningPair.Z, 2));
                }
                done(player, Step.LOGOUT);
                break;
            case LOGOUT:
                if (a && paid < 40) return;
                if (a && copperSync() && paid != stageStart + MiningPair.COPPER_UPDATES)
                    throw new AssertionError("Extra finish charge");
                stageStart = paid;
                done(player, Step.RELOAD);
                if (a) {
                    disconnect(mc);
                    connecting = false;
                }
                break;
            case RELOAD:
                if (a && (player == original || paid != stageStart)) throw new AssertionError("Lost mining charge");
                done(player, Step.EXIT);
                break;
            case EXIT:
                if (paid != stageStart) throw new AssertionError("Mining resumed");
                record(MiningPair.describe(player, a) + " " + PairState.describe(player));
                finished = true;
                disconnect(mc);
                mc.shutdown();
                break;
            default:
                throw new AssertionError(step);
        }
    }

    private void done(EntityPlayer player, Step next) throws IOException {
        String detail = rowingSync() ? "rowCost=" + RowingPair.cost(player, a)
            : miningSync() ? MiningPair.describe(player, a)
                : poisonSync() ? PoisonPair.describe(player)
                    : coldWater() ? "wetUpdates=" + updates : "jumpCharge=" + (charged ? .2f : 0);
        record(
            placementSync() ? PlacementPair.describe(player, a)
                : foodUse() ? FoodUsePair.describe(player) : detail + " " + PairState.describe(player));
        step = next;
        ticks = 0;
    }

    private static void disconnect(Minecraft mc) {
        mc.theWorld.sendQuittingDisconnectingPacket();
        mc.loadWorld(null);
        mc.displayGuiScreen(new GuiMainMenu());
    }
}
