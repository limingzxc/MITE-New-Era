package com.github.limingzxc.mitenewera.testing.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.profiler.Profiler;
import net.minecraft.util.MovementInput;
import net.minecraft.util.Session;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.WorldEvent;

import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Exercise the local input loop with no active world, connection or physical keyboard input. */
@SideOnly(Side.CLIENT)
public final class PlayerEnergyMovementClientCheck {

    private PlayerEnergyMovementClientCheck() {}

    public static void verify() {
        Minecraft minecraft = Minecraft.getMinecraft();
        PlayerControllerMP original = minecraft.playerController;
        NetworkManager network = new NetworkManager(true);
        NetHandlerPlayClient handler = new NetHandlerPlayClient(minecraft, null, network);
        WorldClient world = new WorldClient(
            handler,
            new WorldSettings(0L, WorldSettings.GameType.SURVIVAL, false, false, WorldType.DEFAULT),
            0,
            EnumDifficulty.NORMAL,
            new Profiler());
        try {
            minecraft.playerController = new PlayerControllerMP(minecraft, handler);
            EntityPlayerSP player = new EntityPlayerSP(
                minecraft,
                world,
                new Session("", "00000000000000000000000000000001", "", "legacy"),
                0);
            player.noClip = true;
            player.setPosition(16, 120, 16);
            player.movementInput = new MovementInput() {

                @Override
                public void updatePlayerMoveState() {
                    moveForward = 1;
                }
            };
            player.getFoodStats()
                .setFoodLevel(0);
            doubleTap(player);
            require(!player.isSprinting(), "Before the first snapshot vanilla food still gates sprint");
            snapshot(player, 0, 1);
            doubleTap(player);
            require(player.isSprinting(), "Nutrition alone must allow double-tap sprint even at vanilla food 0");
            player.onLivingUpdate();
            require(player.isSprinting(), "Nutrition must sustain sprint");
            player.getFoodStats()
                .setFoodLevel(20);
            snapshot(player, 0, 0);
            player.getEntityAttribute(SharedMonsterAttributes.movementSpeed)
                .setBaseValue(.075f);
            player.onLivingUpdate();
            require(!player.isSprinting(), "An empty snapshot must interrupt sprint despite vanilla food 20");
            doubleTap(player);
            require(!player.isSprinting(), "Empty double tap must be rejected");
            require(player.getAIMoveSpeed() == .075f, "Do not double-scale the received walk attribute");
            require(player.jumpMovementFactor == .015f, "Air control must be scaled once per update");
            player.capabilities.allowFlying = true;
            doubleTap(player);
            require(player.isSprinting(), "Flight permission must bypass sprint restriction");
            require(Math.abs(player.jumpMovementFactor - .0195f) < .000001f, "Still scale sprint air control");
            player.capabilities.allowFlying = false;
            player.onLivingUpdate();
            require(!player.isSprinting(), "Revoking flight must cancel an empty sprint");
            snapshot(player, 1, 0);
            player.onLivingUpdate();
            require(player.jumpMovementFactor == .02f, "Restoring energy must restore air control");
            doubleTap(player);
            require(player.isSprinting(), "Satiation alone must allow sprint");
            player.isCollidedHorizontally = true;
            player.onLivingUpdate();
            require(!player.isSprinting(), "Vanilla collision must still cancel sprint");
            verifyFoodPrediction(player);
            SurvivalClientCheck.verify(player);
        } finally {
            minecraft.playerController = original;
            MinecraftForge.EVENT_BUS.post(new WorldEvent.Unload(world));
            handler.cleanup();
        }
    }

    private static void verifyFoodPrediction(EntityPlayerSP player) {
        player.isCollidedHorizontally = false;
        PlayerState state = PlayerStateModule.get(player);
        ItemStack apple = new ItemStack(Items.apple, 2);
        player.inventory.setInventorySlotContents(player.inventory.currentItem, apple);
        player.getFoodStats()
            .setFoodLevel(20);
        state.applySnapshot(
            PlayerState.createNewPlayer()
                .toNBT());
        apple.useItemRightClick(player.worldObj, player);
        require(!player.isUsingItem(), "B04-09 disabled snapshot must preserve vanilla full-food refusal");
        snapshot(player, 0, 0);
        apple.useItemRightClick(player.worldObj, player);
        require(player.getItemInUse() == apple && player.getItemInUseCount() == 32, "B04-09 prediction missing");
        player.getFoodStats()
            .setFoodLevel(0);
        NBTTagCompound before = state.toNBT();
        apple.onFoodEaten(player.worldObj, player);
        require(
            before.equals(state.toNBT()) && apple.stackSize == 2
                && player.getFoodStats()
                    .getFoodLevel() == 0,
            "B04-09 client finish must not predict consumption or either reward");
        player.clearItemInUse();
        snapshot(player, 2, 1);
        doubleTap(player);
        require(player.isSprinting(), "B04-09 apple snapshot must restore local sprint despite vanilla food zero");
    }

    private static void doubleTap(EntityPlayerSP player) {
        for (int i = 0; i < 2; i++) {
            player.onGround = true;
            player.movementInput.moveForward = 0;
            player.onLivingUpdate();
        }
    }

    private static void snapshot(EntityPlayerSP player, int satiation, int nutrition) {
        PlayerState authority = PlayerState.createNewPlayer();
        authority.setFoodState(satiation, nutrition, 0, 0, 0, 0);
        NBTTagCompound snapshot = authority.toNBT();
        snapshot.setBoolean("movementFoodBridge", true);
        PlayerStateModule.get(player)
            .applySnapshot(snapshot);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError("B06-09: " + message);
    }
}
