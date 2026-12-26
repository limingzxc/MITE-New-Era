package com.github.limingzxc.mitenewera.combat;

import java.util.UUID;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.IChatComponent;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.util.FakePlayer;

import com.github.limingzxc.mitenewera.MiteNewEra;
import com.github.limingzxc.mitenewera.entity.Ghoul;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

/** COMBAT-008 on a disposable server. Only the animal candidates enter the world. */
public final class GhoulHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "G03-01-ghoul-combat";
    }

    @Override
    public void verify(HostTestContext context) {
        require(Boolean.getBoolean("mitenewera.runHostTests"), "Disposable Forge host fixture required");
        require(context.getWorld() instanceof WorldServer, "Expected a dedicated server world");
        WorldServer world = (WorldServer) context.getWorld();
        require(
            world.getWorldInfo()
                .getTerrainType() == WorldType.FLAT,
            "Disposable flat world required");
        EnumDifficulty difficulty = world.difficultySetting;
        try {
            world.difficultySetting = EnumDifficulty.NORMAL;
            Ghoul ghoul = create(world);
            verifyPlayers(world, ghoul);
            verifyPrey(world);
            require(!world.loadedEntityList.contains(ghoul), "Combat fixture leaked into the world");
        } finally {
            world.difficultySetting = difficulty;
        }
    }

    static Ghoul create(WorldServer world) {
        Entity registered = EntityList.createEntityByName("mitenewera.ghoul", world);
        require(registered instanceof Ghoul, "Registered factory did not create a ghoul");
        Ghoul ghoul = (Ghoul) registered;
        ghoul.setPosition(8.5, 4, 8.5);
        require(
            ghoul.getEntityAttribute(SharedMonsterAttributes.followRange)
                .getBaseValue() == 40,
            "Follow range");
        require(
            ghoul.getEntityAttribute(SharedMonsterAttributes.movementSpeed)
                .getBaseValue() == 0.28,
            "Speed");
        require(
            ghoul.getEntityAttribute(SharedMonsterAttributes.attackDamage)
                .getBaseValue() == 5,
            "Damage");
        require(ghoul.getCreatureAttribute() == EnumCreatureAttribute.UNDEFINED && !ghoul.isEntityUndead(), "Type");
        return ghoul;
    }

    private static void verifyPlayers(WorldServer world, Ghoul ghoul) {
        // Reproduce the original fixture's rejected damage without relying on a fixed health cap.
        FakePlayer fake = new FakePlayer(world, new GameProfile(UUID.randomUUID(), "MNEGhoulWounded"));
        fake.setHealth(20);
        float initial = fake.getHealth();
        boolean accepted = ghoul.attackEntityAsMob(fake);
        MiteNewEra.LOG.info("G03-01 FakePlayer accepted={} health={} -> {}", accepted, initial, fake.getHealth());
        require(!accepted && fake.getHealth() == initial, "Expected Forge FakePlayer to reject damage");
        expectSlow(fake, 0);

        Subject wounded = new Subject(world);
        double speed = wounded.speed();
        require(ghoul.attackEntityAsMob(wounded) && wounded.getHealth() == 1, "Expected 6 -> 1 on Normal");
        expectSlow(wounded, 50);
        require(wounded.speed() < speed, "Slow did not reduce movement speed");
        wounded.tickEffects();
        expectSlow(wounded, 49);
        require(!ghoul.attackEntityAsMob(wounded) && wounded.getHealth() == 1, "Hurt protection bypassed");
        expectSlow(wounded, 49);
        NBTTagCompound save = new NBTTagCompound();
        wounded.writeToNBT(save);
        Subject loaded = new Subject(world);
        loaded.readFromNBT(save);
        expectSlow(loaded, 49);
        for (int i = 0; i < 48; i++) loaded.tickEffects();
        expectSlow(loaded, 1);
        loaded.tickEffects();
        expectSlow(loaded, 0);
        require(loaded.speed() == speed, "Slow modifier survived expiration");
        MiteNewEra.LOG.info("G03-01 Normal 6 -> 1, amplifier 5, NBT 50 -> 49 -> 1 -> expired, speed restored");

        Subject protectedPlayer = new Subject(world);
        protectedPlayer.setAbsorptionAmount(5);
        require(ghoul.attackEntityAsMob(protectedPlayer), "Absorbed hit must reach damage handling");
        require(protectedPlayer.getHealth() == 6 && protectedPlayer.getAbsorptionAmount() == 0, "Full absorption");
        expectSlow(protectedPlayer, 0);

        Subject partial = new Subject(world);
        partial.setAbsorptionAmount(4);
        require(
            ghoul.attackEntityAsMob(partial) && partial.getHealth() == 5 && partial.getAbsorptionAmount() == 0,
            "Partial absorption did not leave one damage");
        expectSlow(partial, 50);

        Subject rejected = new Subject(world);
        rejected.capabilities.disableDamage = true;
        require(!ghoul.attackEntityAsMob(rejected) && rejected.getHealth() == 6, "Invulnerable hit accepted");
        expectSlow(rejected, 0);

        Subject killed = new Subject(world);
        killed.setHealth(5);
        require(ghoul.attackEntityAsMob(killed) && !killed.isEntityAlive(), "Exact lethal hit should kill");
        expectSlow(killed, 0);

        Subject attacker = new Subject(world);
        attacker.onGround = true;
        float before = ghoul.getHealth();
        attacker.attackTargetEntityWithCurrentItem(ghoul);
        require(ghoul.getHealth() < before && ghoul.isEntityAlive(), "Player melee did not damage the ghoul");
        expectSlow(attacker, 0);
    }

    private static void verifyPrey(WorldServer world) {
        EntityCow calf = new EntityCow(world);
        calf.setGrowingAge(-100);
        calf.setPosition(8.5, 4, 10.5);
        EntityWolf pet = new EntityWolf(world);
        pet.setTamed(true);
        pet.setPosition(8.5, 4, 11.5);
        EntityCow cow = new EntityCow(world);
        cow.setPosition(8.5, 4, 14.5);
        try {
            require(world.spawnEntityInWorld(calf) && world.spawnEntityInWorld(pet), "Animal setup");
            Ghoul hunter = create(world);
            hunter.onGround = true;
            hunter.onUpdate();
            require(hunter.getAttackTarget() == null, "Provisional calf/pet exclusion");
            require(world.spawnEntityInWorld(cow), "Cow setup");
            for (int tick = 0; tick < 6 && hunter.getAttackTarget() == null; tick++) hunter.onUpdate();
            require(hunter.getAttackTarget() == cow, "Did not select eligible animal");
            require(Math.abs(hunter.getAIMoveSpeed() - 0.28F) < 0.0001, "Navigation speed " + hunter.getAIMoveSpeed());
            for (int tick = 0; tick < 100 && cow.getHealth() == 10; tick++) hunter.onUpdate();
            require(cow.getHealth() == 5, "Animal chase did not reach first melee hit");
            expectSlow(cow, 50);
        } finally {
            for (Entity animal : new Entity[] { calf, pet, cow }) {
                if (world.loadedEntityList.contains(animal)) world.removePlayerEntityDangerously(animal);
            }
        }
    }

    static void expectSlow(EntityLivingBase victim, int remaining) {
        PotionEffect effect = victim.getActivePotionEffect(Potion.moveSlowdown);
        require(
            remaining == 0 ? effect == null
                : effect != null && effect.getDuration() == remaining && effect.getAmplifier() == 5,
            "Expected " + remaining + " ticks of slowness, got " + effect);
    }

    // Forge FakePlayer is invulnerable. Leave the real player damage and effect callbacks intact.
    private static final class Subject extends EntityPlayer {

        Subject(WorldServer world) {
            super(world, new GameProfile(UUID.randomUUID(), "MNEGhoul"));
            setPosition(8.5, 4, 9.5);
            setHealth(6);
            require(getHealth() == 6 && !world.playerEntities.contains(this), "Expected isolated player");
        }

        double speed() {
            return getEntityAttribute(SharedMonsterAttributes.movementSpeed).getAttributeValue();
        }

        void tickEffects() {
            updatePotionEffects();
        }

        @Override
        public void addChatMessage(IChatComponent message) {}

        @Override
        public boolean canCommandSenderUseCommand(int permissionLevel, String command) {
            return false;
        }

        @Override
        public ChunkCoordinates getPlayerCoordinates() {
            return new ChunkCoordinates(8, 4, 9);
        }
    }

    static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
