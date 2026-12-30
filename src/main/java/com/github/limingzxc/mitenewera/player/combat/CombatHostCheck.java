package com.github.limingzxc.mitenewera.player.combat;

import static com.github.limingzxc.mitenewera.testing.SurvivalFixture.require;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.util.DamageSource;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;

import com.github.limingzxc.mitenewera.content.EarlyContent;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.github.limingzxc.mitenewera.testing.SurvivalFixture;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

public final class CombatHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "E02-01-early-combat";
    }

    private EntityLivingBase watched;
    private boolean cancelAttack, cancelHurt;
    private int attacks, hurts;

    @SubscribeEvent
    public void attack(LivingAttackEvent event) {
        if (event.entityLiving == watched) attacks++;
    }

    @SubscribeEvent
    public void hurt(LivingHurtEvent event) {
        if (event.entityLiving == watched) {
            hurts++;
            if (cancelHurt) event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void swing(AttackEntityEvent event) {
        if (cancelAttack && event.target == watched) event.setCanceled(true);
    }

    @Override
    public void verify(HostTestContext context) {
        try (SurvivalFixture f = new SurvivalFixture(context)) {
            MinecraftForge.EVENT_BUS.register(this);
            try {
                attacks = hurts = 0;
                cancelHurt = cancelAttack = false;
                f.player.setHealth(6);
                EntityCow cow = new EntityCow(f.world);
                cow.setPosition(f.player.posX + 1, f.player.posY, f.player.posZ);
                watched = cow;
                float full = cow.getHealth();
                require(full == 20 && cow.getMaxHealth() == 20, "Cow default health");
                EntitySkeleton skeleton = new EntitySkeleton(f.world);
                EntitySpider spider = new EntitySpider(f.world);
                require(
                    skeleton.getHealth() == 6 && spider.getHealth() == 12
                        && skeleton.getEntityAttribute(SharedMonsterAttributes.attackDamage)
                            .getBaseValue() == 4
                        && spider.getEntityAttribute(SharedMonsterAttributes.attackDamage)
                            .getBaseValue() == 4,
                    "Night mob bases");
                f.state.setFoodState(0, 0, 0, 0, 0, 0);
                cancelAttack = true;
                f.player.attackTargetEntityWithCurrentItem(cow);
                require(f.state.getHunger() == 0 && attacks == 0, "Cancelled attack charged");
                cancelAttack = false;
                f.player.attackTargetEntityWithCurrentItem(cow);
                require(
                    cow.getHealth() == full && cow.motionX > 0
                        && cow.hurtResistantTime == 0
                        && f.state.getHunger() == .3f
                        && hurts == 0,
                    "Weak strike did not stop after push");
                f.equip(new ItemStack(Items.stick));
                f.player.attackTargetEntityWithCurrentItem(cow);
                require(cow.getHealth() == full - 1 && f.state.getHunger() == .6f, "Stick did not protect hands");
                ItemStack knife = EarlyContent.KNIFE.crafted(2);
                f.equip(knife);
                f.player.attackTargetEntityWithCurrentItem(cow);
                require(
                    cow.getHealth() == full - 1 && f.state.getHunger() == .6f + .3f && knife.getItemDamage() == 0,
                    "Resisted hit or cost");
                f.state.setFoodState(6, 6, 0, 0, 0, 0);
                cow.hurtResistantTime = 0;
                f.player.attackTargetEntityWithCurrentItem(cow);
                require(knife.getItemDamage() == 50 && hurts == 2, "Tool wear or duplicate hurt");
                EntityZombie zombie = new EntityZombie(f.world);
                zombie.setPosition(f.x, f.y, f.z);
                zombie.setHealth(20);
                watched = zombie;
                int before = hurts;
                zombie.attackEntityFrom(DamageSource.cactus, 6);
                zombie.attackEntityFrom(DamageSource.cactus, 6);
                zombie.attackEntityFrom(DamageSource.cactus, 9);
                require(zombie.getHealth() == 11 && hurts - before == 2, "PC-013 repeat and delta");
                zombie.attackEntityFrom(DamageSource.cactus, 9.5f);
                require(zombie.getHealth() == 11 && hurts - before == 2, "Sub-point delta reached defense");
                watched = f.player;
                attacks = hurts = 0;
                f.state.setFoodState(6, 6, 0, 0, 0, 0);
                f.player.setAbsorptionAmount(10);
                f.player.attackEntityFrom(DamageSource.cactus, 3);
                require(
                    f.player.getHealth() == 5 && f.player.getAbsorptionAmount() == 7
                        && f.state.getHunger() == .3f
                        && attacks == 1
                        && hurts == 1,
                    "PC-016 source cost, absorption or duplicated hook");
                f.player.hurtResistantTime = 0;
                f.player.setAbsorptionAmount(0);
                cancelHurt = true;
                f.player.attackEntityFrom(DamageSource.cactus, 4);
                require(f.player.getHealth() == 5 && f.state.getHunger() == .3f, "Cancelled hurt changed health");
                cancelHurt = false;
                f.player.hurtResistantTime = 0;
                f.player.setHealth(6);
                f.player.attackEntityFrom(DamageSource.cactus, 5);
                require(f.player.getHealth() == 1 && f.state.getHunger() == .6f, "Cost scaled with health loss");
                f.player.hurtResistantTime = 0;
                f.player.setHealth(6);
                f.player.inventory.armorInventory[0] = new ItemStack(Items.iron_boots);
                f.player.inventory.armorInventory[1] = new ItemStack(Items.iron_leggings);
                f.player.inventory.armorInventory[2] = new ItemStack(Items.iron_chestplate);
                f.player.inventory.armorInventory[3] = new ItemStack(Items.iron_helmet);
                f.player.attackEntityFrom(DamageSource.cactus, 10);
                int wear = 0;
                for (ItemStack armor : f.player.inventory.armorInventory) wear += armor.getItemDamage();
                require(
                    Math.abs(f.player.getHealth() - 4) < 1e-5 && wear == 8,
                    "Iron snapshot or distributed wear " + wear);
                for (ItemStack armor : f.player.inventory.armorInventory) armor.setItemDamage(armor.getMaxDamage() - 1);
                f.player.hurtResistantTime = 0;
                f.player.setHealth(6);
                f.player.attackEntityFrom(DamageSource.cactus, 2);
                require(f.player.getHealth() == 4, "Broken armor still protected");
                for (ItemStack armor : f.player.inventory.armorInventory) require(
                    armor != null && armor.getItemDamage() == armor.getMaxDamage() - 1,
                    "Combat destroyed worn armor");
                for (ItemStack armor : f.player.inventory.armorInventory) armor.setItemDamage(0);
                f.player.hurtResistantTime = 0;
                f.player.attackEntityFrom(DamageSource.inWall, 1);
                require(f.player.getHealth() == 3, "Absolute damage blocked");
                f.player.hurtResistantTime = 0;
                f.player.attackEntityFrom(DamageSource.drown, 1);
                require(f.player.getHealth() == 2, "Unblockable damage blocked");
                f.player.setHealth(6);
                f.player.hurtResistantTime = 0;
                f.player.attackEntityFrom(DamageSource.onFire, 2);
                for (ItemStack armor : f.player.inventory.armorInventory)
                    require(armor.getItemDamage() == 0, "Metal fire immunity");
                f.player.setHealth(6);
                f.player.hurtResistantTime = 0;
                f.player.attackEntityFrom(DamageSource.lava, 9);
                wear = 0;
                for (ItemStack armor : f.player.inventory.armorInventory) wear += armor.getItemDamage();
                require(wear == 80, "Metal lava wear " + wear);
                java.util.Arrays.fill(f.player.inventory.armorInventory, null);
                f.player.hurtResistantTime = 0;
                f.player.setHealth(6);
                f.player.attackEntityFrom(DamageSource.setExplosionSource(null), 2);
                require(f.player.getHealth() == 3, "Explosion scaled twice " + f.player.getHealth());
                require(
                    zombie.getEntityAttribute(SharedMonsterAttributes.attackDamage)
                        .getBaseValue() == 5,
                    "Zombie base damage");
                f.player.hurtResistantTime = 0;
                f.player.setHealth(6);
                f.player.attackEntityFrom(DamageSource.causeMobDamage(zombie), 5);
                require(f.player.getHealth() == 1, "Mob received additional host difficulty multiplier");
                require(
                    !Potion.poison.isReady(101, 0) && Potion.poison.isReady(100, 0) && !Potion.poison.isReady(25, 0),
                    "Poison phase");
                cow.hurtResistantTime = 0;
                cow.setHealth(1);
                Potion.poison.performEffect(cow, 0);
                require(cow.getHealth() == 0, "Poison kept vanilla last point");
            } finally {
                MinecraftForge.EVENT_BUS.unregister(this);
            }
        }
    }
}
