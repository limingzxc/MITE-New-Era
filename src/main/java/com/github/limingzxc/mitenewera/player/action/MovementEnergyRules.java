package com.github.limingzxc.mitenewera.player.action;

import net.minecraft.entity.player.EntityPlayer;

import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.metabolism.FoodStatsBridge;

/** SURV-024. The server selects the food model even when client JVM properties differ. */
public final class MovementEnergyRules {

    private MovementEnergyRules() {}

    public static float adjustSpeed(float base, boolean hasFoodEnergy) {
        return hasFoodEnergy ? base : base * 0.75f;
    }

    public static boolean enabled(EntityPlayer player) {
        return player.worldObj.isRemote ? PlayerStateModule.get(player)
            .usesServerFoodEnergy() : FoodStatsBridge.isEnabled();
    }

    public static boolean maySprint(EntityPlayer player) {
        return !enabled(player) || player.capabilities.allowFlying
            || PlayerStateModule.get(player)
                .hasFoodEnergy();
    }
}
