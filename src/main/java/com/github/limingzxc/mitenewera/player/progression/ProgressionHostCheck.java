package com.github.limingzxc.mitenewera.player.progression;

import java.util.UUID;

import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.world.WorldServer;

import com.github.limingzxc.mitenewera.network.PlayerStateSyncMessage;
import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

/** Real public EntityPlayer entry points on isolated entities; no connected clients or operator state. */
public final class ProgressionHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "B01-02-progression-bridge";
    }

    @Override
    public void verify(HostTestContext context) {
        require(ProgressionBridge.isEnabled(), "The progression fixture requires the explicit opt-in property");
        require(context.getWorld() instanceof WorldServer, "A real server world is required");
        WorldServer world = (WorldServer) context.getWorld();
        EntityPlayerMP player = createPlayer(world);
        PlayerState state = PlayerStateModule.get(player);
        require(player.getMaxHealth() == 6 && player.getHealth() == 6, "New player capacity must initialize to six");

        player.addExperience(19);
        require(state.getRawXp() == 19 && player.experienceLevel == 0, "19 XP must remain level zero");
        player.addExperience(1);
        require(
            state.getRawXp() == 20 && player.experienceLevel == 1,
            "19+1 must cross the R196 level-one threshold once");
        require(player.getScore() == 20, "Positive XP must update score once, not through both vanilla and MITE");
        player.addExperience(29);
        require(state.getRawXp() == 49 && player.experienceLevel == 1, "49 XP must remain level one");
        player.addExperience(1);
        require(state.getRawXp() == 50 && player.experienceLevel == 2, "49+1 must cross the R196 level-two threshold");
        player.addExperience(150);
        require(player.getMaxHealth() == 8 && player.getHealth() == 6, "Capacity upgrade must not heal");
        player.setHealth(8);
        state.setFoodState(8, 8, 3.9f, 1.25f, .8f, .3f);
        player.addExperience(-1);
        require(
            state.getRawXp() == 199 && player.experienceTotal == 199 && player.experienceLevel == 4,
            "The original XP entry point must publish one coherent level-four projection");
        require(
            player.getMaxHealth() == 6 && player.getHealth() == 6
                && state.getSatiation() == 6
                && state.getNutrition() == 6,
            "PC-003 downgrade must clamp live health and both authoritative food stores");
        require(player.getScore() == 200, "Negative XP must not subtract score");
        player.addExperience(1);
        require(
            player.getMaxHealth() == 8 && player.getHealth() == 6
                && state.getSatiation() == 6
                && state.getNutrition() == 6,
            "Reverse upgrade must not refill health or either food store");
        require(
            state.getHunger() == 3.9f && state.getNutritionOnlyHunger() == 1.25f
                && state.getHealProgress() == .8f
                && state.getStarveProgress() == .3f,
            "XP commits must not reset metabolism progress");

        NBTTagCompound saved = new NBTTagCompound();
        player.writeToNBT(saved);
        // The obsolete vanilla fields are compatibility output, never another XP input.
        saved.setInteger("XpTotal", 99999);
        saved.setInteger("XpLevel", 99);
        saved.setFloat("XpP", .99f);
        EntityPlayerMP restored = createPlayer(world);
        restored.readFromNBT(saved);
        require(
            PlayerStateModule.get(restored)
                .getRawXp() == 200 && restored.experienceTotal == 200
                && restored.experienceLevel == 5
                && restored.getMaxHealth() == 8
                && restored.getHealth() == 6,
            "Real Entity NBT must restore authoritative XP and overwrite stale vanilla projections");

        ByteBuf buffer = Unpooled.buffer();
        try {
            new PlayerStateSyncMessage(player.getEntityId(), player.dimension, state.toNBT()).toBytes(buffer);
            PlayerStateSyncMessage decoded = new PlayerStateSyncMessage();
            decoded.fromBytes(buffer);
            PlayerState copy = PlayerState.createNewPlayer();
            copy.readFromNBT(decoded.getState());
            require(copy.getRawXp() == 200, "The existing snapshot codec must retain signed raw XP");
        } finally {
            buffer.release();
        }

        EntityPlayerMP debtor = createPlayer(world);
        debtor.addExperience(-20);
        require(debtor.experienceLevel == -1, "Negative XP must retain negative levels");
        debtor.addExperience(-1);
        require(
            debtor.experienceLevel == -2 && PlayerStateModule.get(debtor)
                .getRawXp() == -21,
            "PC-002 negative boundary must be handled by the real entry point");
        debtor.addExperience(-1000);
        require(
            debtor.experienceLevel == -40 && PlayerStateModule.get(debtor)
                .getRawXp() == -800,
            "Authoritative XP must retain the -800 floor");
        debtor.capabilities.isCreativeMode = true;
        debtor.addExperience(0);
        require(
            debtor.experienceLevel == 0 && PlayerStateModule.get(debtor)
                .getRawXp() == -800,
            "Creative mode changes the derived negative level, not the stored signed XP");

        NBTTagCompound beforeLevelWrite = state.toNBT();
        player.addExperienceLevel(1);
        require(
            beforeLevelWrite.equals(state.toNBT()) && player.experienceLevel == 5,
            "A rejected independent level write must leave the authority and projection unchanged");
        player.addExperienceLevel(-1);
        require(
            beforeLevelWrite.equals(state.toNBT()) && player.experienceLevel == 5,
            "A rejected independent level cost must not create a second XP authority");

        EntityPlayerMP overflow = createPlayer(world);
        overflow.addExperience(Integer.MAX_VALUE);
        NBTTagCompound beforeOverflow = PlayerStateModule.get(overflow)
            .toNBT();
        int scoreBeforeOverflow = overflow.getScore();
        try {
            overflow.addExperience(1);
            throw new AssertionError("Positive XP overflow must be rejected");
        } catch (ArithmeticException expected) {
            require(
                beforeOverflow.equals(
                    PlayerStateModule.get(overflow)
                        .toNBT())
                    && overflow.experienceTotal == Integer.MAX_VALUE
                    && overflow.getScore() == scoreBeforeOverflow,
                "Rejected overflow must not partly alter the authority, projection or score");
        }
        EntityPig pig = new EntityPig(world);
        pig.getEntityAttribute(SharedMonsterAttributes.maxHealth)
            .setBaseValue(13);
        require(pig.getMaxHealth() == 13, "Nonplayer maximum health must retain the vanilla attribute path");
    }

    private static EntityPlayerMP createPlayer(WorldServer world) {
        return new EntityPlayerMP(
            MinecraftServer.getServer(),
            world,
            new GameProfile(UUID.randomUUID(), "MNEProgressionFixture"),
            new ItemInWorldManager(world));
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
