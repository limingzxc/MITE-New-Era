package com.github.limingzxc.mitenewera.testing.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.MovementInput;

import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.metabolism.FoodStatsBridge;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** B06-09. Exercise the local player's actual sprint input in the disposable client world. */
@SideOnly(Side.CLIENT)
public final class SprintClientCheck {

    private SprintClientCheck() {}

    public static void verify(Minecraft mc) {
        EntityPlayerSP player = mc.thePlayer;
        PlayerState state = PlayerStateModule.get(player);
        KeyBinding sprint = mc.gameSettings.keyBindSprint;
        boolean pressed = sprint.getIsKeyPressed();
        player.movementInput = new MovementInput() {

            @Override
            public void updatePlayerMoveState() {
                moveForward = 1f;
            }
        };
        try {
            KeyBinding.setKeyBindState(sprint.getKeyCode(), true);
            state.setFoodState(0, 1, 0, 0, 0, 0);
            check(player, 0, true, "nutrition alone");
            state.setFoodState(0, 0, 0, 0, 0, 0);
            check(player, 20, false, "stop despite full vanilla meter");
            check(player, 20, false, "reject restart");
            player.capabilities.allowFlying = true;
            check(player, 0, true, "flight exception");
            player.capabilities.allowFlying = false;
            check(player, 0, false, "lost flight");
            state.setFoodState(1, 0, 0, 0, 0, 0);
            player.addPotionEffect(new PotionEffect(Potion.blindness.id, 20));
            check(player, 1, false, "blindness");
            player.removePotionEffect(Potion.blindness.id);
            check(player, 1, true, "satiation alone");
            player.isCollidedHorizontally = true;
            check(player, 1, false, "collision");
            System.setProperty(FoodStatsBridge.ENABLE_PROPERTY, "false");
            check(player, 6, false, "vanilla threshold");
            check(player, 7, true, "vanilla sprint");
        } finally {
            KeyBinding.setKeyBindState(sprint.getKeyCode(), pressed);
            System.setProperty(FoodStatsBridge.ENABLE_PROPERTY, "true");
        }
    }

    private static void check(EntityPlayerSP player, int vanilla, boolean expected, String label) {
        player.getFoodStats()
            .setFoodLevel(vanilla);
        player.onLivingUpdate();
        if (player.isSprinting() != expected || player.getFoodStats()
            .getFoodLevel() != vanilla) throw new AssertionError("Sprint gate or food projection failed: " + label);
    }
}
