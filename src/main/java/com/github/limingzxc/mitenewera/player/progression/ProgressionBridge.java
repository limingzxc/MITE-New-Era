package com.github.limingzxc.mitenewera.player.progression;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;

import com.github.limingzxc.mitenewera.network.PlayerStateNetwork;
import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;

/** Opt-in B01 host experiment. The extended property owns XP; vanilla fields are projections. */
public final class ProgressionBridge {

    public static final String ENABLE_PROPERTY = "mitenewera.enableProgressionBridge";

    private ProgressionBridge() {}

    public static boolean isEnabled() {
        return Boolean.getBoolean(ENABLE_PROPERTY);
    }

    /** Called only from the server's game-thread experience entry point. */
    public static void changeExperience(EntityPlayer player, int delta) {
        if (!isEnabled()) throw new IllegalStateException("The experimental progression bridge is disabled");
        if (player.worldObj == null || player.worldObj.isRemote) {
            throw new IllegalArgumentException("Only a server player can change authoritative experience");
        }
        PlayerState state = PlayerStateModule.getOrCreate(player);
        ProgressionRules.ExperienceChange change = state
            .changeExperience(delta, player.capabilities.isCreativeMode, player.getHealth());
        projectVanillaFields(player, state);
        if (change.getLevel() < change.getOldLevel()) player.setHealth(change.getHealth());
        if (delta > 0) player.addScore(delta);
        if (player instanceof EntityPlayerMP && ((EntityPlayerMP) player).playerNetServerHandler != null) {
            PlayerStateNetwork.sendTo((EntityPlayerMP) player, state);
        }
    }

    /** No healing or food refill occurs while rebuilding the compatibility projection. */
    public static void projectVanillaFields(EntityPlayer player, PlayerState state) {
        int rawXp = state.getRawXp();
        int level = ProgressionRules.levelForRawXp(rawXp, player.capabilities.isCreativeMode);
        player.experienceTotal = rawXp;
        player.experienceLevel = level;
        // The negative-XP HUD remains a later task. This placeholder is explicit
        // and does not invent a legacy negative-level bar interpolation.
        player.experience = rawXp < 0 ? 0.0f
            : (float) (rawXp - ProgressionRules.xpRequiredForLevel(level))
                / (float) (ProgressionRules.xpRequiredForLevel(level + 1) - ProgressionRules.xpRequiredForLevel(level));
    }

    public static int capacity(EntityPlayer player) {
        PlayerState state = PlayerStateModule.get(player);
        int rawXp = state == null ? 0 : state.getRawXp();
        boolean creative = player.capabilities != null && player.capabilities.isCreativeMode;
        return ProgressionRules.capacityForLevel(ProgressionRules.levelForRawXp(rawXp, creative));
    }
}
