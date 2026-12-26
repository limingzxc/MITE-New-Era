package com.github.limingzxc.mitenewera.player.effect;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.UUID;

import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.IChatComponent;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.progression.ProgressionBridge;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

/** SURV-052. Exercise the host effect callbacks and the player's level-based maximum health. */
public final class AbsorptionHostCheck implements HostRuleCheck {

    private static final Potion ABSORPTION = Potion.field_76444_x;
    private static final Potion HEALTH_BOOST = Potion.field_76434_w;

    @Override
    public String id() {
        return "B05-04-absorption";
    }

    @Override
    public void verify(HostTestContext context) throws IOException {
        World world = context.getWorld();
        require(world instanceof WorldServer && ProgressionBridge.isEnabled(), "Expected server progression");
        Subject player = new Subject(world, new GameProfile(UUID.randomUUID(), "MNEAbsorption"));
        require(
            PlayerStateModule.get(player)
                .getRawXp() == 0 && player.experienceLevel == 0,
            "Expected level zero");
        player.expect(0, 0);

        // A nonzero starting balance makes a second removal visible even with the host's zero clamp.
        player.setAbsorptionAmount(2);
        player.addPotionEffect(new PotionEffect(ABSORPTION.id, 40, 1));
        player.expect(10, 40);
        player.removePotionEffect(ABSORPTION.id);
        player.expect(2, 0);
        player.removePotionEffect(ABSORPTION.id);
        player.expect(2, 0);

        IAttributeInstance maxHealth = player.getEntityAttribute(SharedMonsterAttributes.maxHealth);
        double base = maxHealth.getAttributeValue();
        player.addPotionEffect(new PotionEffect(HEALTH_BOOST.id, 40, 0));
        require(maxHealth.getAttributeValue() > base, "Health Boost did not modify the host attribute");
        player.expect(2, 0);
        player.addPotionEffect(new PotionEffect(ABSORPTION.id, 40, 0));
        player.expect(6, 40);
        player.clearActivePotions();
        require(!player.isPotionActive(HEALTH_BOOST) && maxHealth.getAttributeValue() == base, "Boost survived clear");
        player.expect(2, 0);
        player.clearActivePotions();
        player.expect(2, 0);

        player.addPotionEffect(new PotionEffect(ABSORPTION.id, 3, 1));
        player.advanceEffects();
        player.expect(10, 2);
        Subject loaded = reload(player);
        loaded.expect(10, 2);
        require(
            loaded.getActivePotionEffect(ABSORPTION)
                .getAmplifier() == 1,
            "Lost absorption level on load");
        loaded.advanceEffects();
        loaded.expect(10, 1);
        loaded.advanceEffects();
        loaded.expect(2, 0);
        loaded.advanceEffects();
        loaded.expect(2, 0);
        player.expect(10, 2);
    }

    private static Subject reload(Subject original) throws IOException {
        NBTTagCompound tag = new NBTTagCompound();
        original.writeToNBT(tag);
        File save = File.createTempFile("mne-absorption-", ".dat", new File("."));
        try {
            try (FileOutputStream output = new FileOutputStream(save)) {
                CompressedStreamTools.writeCompressed(tag, output);
            }
            Subject loaded = new Subject(original.worldObj, original.getGameProfile());
            try (FileInputStream input = new FileInputStream(save)) {
                loaded.readFromNBT(CompressedStreamTools.readCompressed(input));
            }
            return loaded;
        } finally {
            if (!save.delete()) throw new IOException("Could not remove fixture save " + save);
        }
    }

    private static final class Subject extends EntityPlayer {

        Subject(World world, GameProfile profile) {
            super(world, profile);
            setPosition(6.5, 250, 6.5);
            setHealth(6);
        }

        void advanceEffects() {
            updatePotionEffects();
        }

        void expect(int amount, int remaining) {
            require(getMaxHealth() == 6 && getHealth() == 6, "Level zero health or capacity changed");
            require(
                getAbsorptionAmount() == amount,
                "Expected absorption " + amount + ", got " + getAbsorptionAmount());
            PotionEffect effect = getActivePotionEffect(ABSORPTION);
            require(
                remaining == 0 ? effect == null : effect != null && effect.getDuration() == remaining,
                "Expected " + remaining + " absorption ticks");
        }

        @Override
        public void addChatMessage(IChatComponent message) {}

        @Override
        public boolean canCommandSenderUseCommand(int permissionLevel, String command) {
            return false;
        }

        @Override
        public ChunkCoordinates getPlayerCoordinates() {
            return new ChunkCoordinates(6, 250, 6);
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
