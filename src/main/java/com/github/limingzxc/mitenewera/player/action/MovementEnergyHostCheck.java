package com.github.limingzxc.mitenewera.player.action;

import java.util.UUID;

import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.world.WorldServer;

import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.metabolism.FoodStatsBridge;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

/** SURV-024. Exercise Forge's own attribute and air-control rebuild on consecutive player updates. */
public final class MovementEnergyHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "B06-09-movement-energy";
    }

    @Override
    public void verify(HostTestContext context) {
        if (!FoodStatsBridge.isEnabled()) throw new AssertionError("Expected active metabolism");
        WorldServer world = (WorldServer) context.getWorld();
        EntityPlayerMP player = new EntityPlayerMP(
            MinecraftServer.getServer(),
            world,
            new GameProfile(UUID.randomUUID(), "MNEEnergy"),
            new ItemInWorldManager(world));
        PlayerState state = PlayerStateModule.getOrCreate(player);
        state.setFoodState(0, 1, .5f, 0, 0, 0);
        check(player, .1, .02);
        state.setFoodState(0, 0, .5f, 0, 0, 0);
        player.setSprinting(true);
        check(player, .075, .015);
        check(player, .075, .015);
        state.setFoodState(1, 0, .5f, 0, 0, 0);
        check(player, .1, .02);

        // A different walk capability and the sprint modifier must both survive the transition.
        NBTTagCompound data = new NBTTagCompound();
        player.capabilities.writeCapabilitiesToNBT(data);
        data.getCompoundTag("abilities")
            .setFloat("walkSpeed", .16f);
        player.capabilities.readCapabilitiesFromNBT(data);
        player.capabilities.allowFlying = true;
        player.setSprinting(true);
        state.setFoodState(0, 0, .5f, 0, 0, 0);
        check(player, .12, .0195);
        if (Math.abs(player.getAIMoveSpeed() - .156) > 1e-6 || player.capabilities.getWalkSpeed() != .16f)
            throw new AssertionError("Lost sprint modifier or rewrote walk capability");
        String previous = System.setProperty(FoodStatsBridge.ENABLE_PROPERTY, "false");
        try {
            check(player, .16, .026);
        } finally {
            if (previous == null) System.clearProperty(FoodStatsBridge.ENABLE_PROPERTY);
            else System.setProperty(FoodStatsBridge.ENABLE_PROPERTY, previous);
        }
    }

    private static void check(EntityPlayerMP player, double walk, double air) {
        player.setPosition(5.5, 249, 5.5);
        player.motionX = player.motionY = player.motionZ = 0;
        PlayerState state = PlayerStateModule.get(player);
        NBTTagCompound before = state.toNBT();
        player.onLivingUpdate();
        double base = player.getEntityAttribute(SharedMonsterAttributes.movementSpeed)
            .getBaseValue();
        if (!(Math.abs(base - walk) < 1e-6 && Math.abs(player.jumpMovementFactor - air) < 1e-6))
            throw new AssertionError(
                "Expected walk/air " + walk + "/" + air + ", got " + base + "/" + player.jumpMovementFactor);
        if (!before.equals(state.toNBT())) throw new AssertionError("Stationary movement changed player state");
    }
}
