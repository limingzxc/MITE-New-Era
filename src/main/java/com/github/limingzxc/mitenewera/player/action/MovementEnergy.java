package com.github.limingzxc.mitenewera.player.action;

import net.minecraft.entity.player.EntityPlayer;

import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.metabolism.FoodMetabolismRules;
import com.github.limingzxc.mitenewera.player.metabolism.FoodStatsBridge;

/** Read the server's food stores or their local snapshot without creating or mutating state. */
public enum MovementEnergy {

    VANILLA,
    AVAILABLE,
    DEPLETED;

    public static MovementEnergy of(EntityPlayer player) {
        if (!FoodStatsBridge.isEnabled()) return VANILLA;
        PlayerState state = PlayerStateModule.get(player);
        if (state == null || state.getOwner() != player) return VANILLA;
        return FoodMetabolismRules.hasFoodEnergy(state.getSatiation(), state.getNutrition()) ? AVAILABLE : DEPLETED;
    }

    public float factor() {
        return this == DEPLETED ? .75f : 1f;
    }

    public boolean maySprint(boolean allowFlying) {
        return this != DEPLETED || allowFlying;
    }
}
