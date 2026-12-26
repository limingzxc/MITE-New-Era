package com.github.limingzxc.mitenewera.entity;

import net.minecraft.command.IEntitySelector;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackOnCollide;
import net.minecraft.entity.ai.EntityAIBreakDoor;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.world.World;

import com.github.limingzxc.mitenewera.MiteNewEra;
import com.github.limingzxc.mitenewera.combat.GhoulCombatRules;

import cpw.mods.fml.common.registry.EntityRegistry;

/** COMBAT-008. First-playable ghoul combat slice. */
public final class Ghoul extends EntityMob {

    public static final String REGISTRY_NAME = "ghoul";
    public static final double FOLLOW_RANGE = 40.0D;
    public static final double MOVEMENT_SPEED = 0.28D;
    public static final double ATTACK_DAMAGE = 5.0D;
    public static final int SLOWNESS_TICKS = 50;
    public static final int SLOWNESS_AMPLIFIER = 5;
    private static final IEntitySelector ELIGIBLE_PREY = new IEntitySelector() {

        @Override
        public boolean isEntityApplicable(Entity entity) {
            if (!(entity instanceof EntityAnimal)) return false;
            EntityAnimal animal = (EntityAnimal) entity;
            boolean tamed = animal instanceof EntityTameable && ((EntityTameable) animal).isTamed();
            return GhoulCombatRules.canPreyUpon(!animal.isChild(), tamed);
        }
    };

    public static void register() {
        EntityRegistry.registerModEntity(
            Ghoul.class,
            REGISTRY_NAME,
            0, // Stable mod-local spawn ID, independent of the global entity list.
            MiteNewEra.INSTANCE,
            64,
            3,
            true);
    }

    public Ghoul(World world) {
        super(world);
        this.setSize(0.6F, 1.8F);
        this.getNavigator()
            .setBreakDoors(true);
        this.tasks.addTask(0, new EntityAISwimming(this));
        this.tasks.addTask(1, new EntityAIBreakDoor(this));
        // Forge navigation multiplies this factor by the movementSpeed attribute.
        this.tasks.addTask(2, new EntityAIAttackOnCollide(this, EntityPlayer.class, 1.0D, true));
        this.tasks.addTask(2, new EntityAIAttackOnCollide(this, EntityAnimal.class, 1.0D, true));
        this.tasks.addTask(6, new EntityAIWander(this, 1.0D));
        this.targetTasks.addTask(1, new EntityAINearestAttackableTarget(this, EntityPlayer.class, 0, true));
        this.targetTasks
            .addTask(2, new EntityAINearestAttackableTarget(this, EntityAnimal.class, 0, true, false, ELIGIBLE_PREY));
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        this.getEntityAttribute(SharedMonsterAttributes.followRange)
            .setBaseValue(FOLLOW_RANGE);
        this.getEntityAttribute(SharedMonsterAttributes.movementSpeed)
            .setBaseValue(MOVEMENT_SPEED);
        this.getEntityAttribute(SharedMonsterAttributes.attackDamage)
            .setBaseValue(ATTACK_DAMAGE);
    }

    @Override
    protected boolean isAIEnabled() {
        return true;
    }

    @Override
    public EnumCreatureAttribute getCreatureAttribute() {
        return EnumCreatureAttribute.UNDEFINED;
    }

    @Override
    public boolean attackEntityAsMob(Entity target) {
        float healthBefore = target instanceof EntityLivingBase ? ((EntityLivingBase) target).getHealth() : 0.0F;
        boolean hitAccepted = super.attackEntityAsMob(target);
        if (!this.worldObj.isRemote && target instanceof EntityLivingBase) {
            EntityLivingBase livingTarget = (EntityLivingBase) target;
            if (GhoulCombatRules.shouldApplySlowness(
                hitAccepted,
                healthBefore,
                livingTarget.getHealth(),
                livingTarget.isEntityAlive())) {
                livingTarget
                    .addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, SLOWNESS_TICKS, SLOWNESS_AMPLIFIER));
            }
        }
        return hitAccepted;
    }
}
