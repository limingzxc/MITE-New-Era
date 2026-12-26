package com.github.limingzxc.mitenewera.combat;

import java.util.UUID;

import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.potion.Potion;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.world.WorldServer;

import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.progression.ProgressionRules;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

/** Isolated, unarmored rule fixture. Neither entity joins the world or invokes vanilla combat. */
public final class CombatHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "E02-01-isolated-combat";
    }

    @Override
    public void verify(HostTestContext context) {
        require(context.getWorld() instanceof WorldServer, "Expected server world");
        WorldServer world = (WorldServer) context.getWorld();
        EntityPlayerMP player = new EntityPlayerMP(
            MinecraftServer.getServer(),
            world,
            new GameProfile(
                UUID.randomUUID(),
                "MNE-" + UUID.randomUUID()
                    .toString()
                    .substring(0, 8)),
            new ItemInWorldManager(world));
        // Above build height, the ladder query is independent of the operator's terrain.
        player.setPosition(0, 300, 0);
        player.setHealth(6);
        player.getEntityAttribute(SharedMonsterAttributes.attackDamage)
            .setBaseValue(4);
        PlayerState state = PlayerStateModule.get(player);
        Target zombie = new Target(world);
        require(player.getHeldItem() == null && state.getRawXp() == 0, "Expected a fresh empty-handed player");
        require(zombie.getHealth() == 20 && zombie.maxHurtResistantTime == 20, "Expected fresh zombie");

        state.setFoodState(0, 0, 0, 0, 0, 0);
        player.onGround = true;
        player.fallDistance = 1;
        require(zombie.hitFrom(player, state) == 4, "Grounded player must not crit");
        require(
            zombie.weakAttempts == 1 && zombie.getHealth() == 20 && zombie.hurtResistantTime == 0,
            "PC-018 must attempt weak knockback without health loss or protection");

        state.setFoodState(6, 0, 0, 0, 0, 0);
        player.onGround = false;
        require(zombie.hitFrom(player, state) == 6, "Falling melee should crit");
        require(
            zombie.getHealth() == 14 && zombie.hurtResistantTime == 20 && zombie.previousAmount() == 6,
            "First hit must commit six damage and start protection");
        zombie.hurtResistantTime = 11;
        zombie.hitFrom(player, state);
        require(zombie.getHealth() == 14 && zombie.hurtResistantTime == 11, "PC-013 must suppress the repeat");
        state.setFoodState(0, 6, 0, 0, 0, 0);
        player.getEntityAttribute(SharedMonsterAttributes.attackDamage)
            .setBaseValue(6);
        require(zombie.hitFrom(player, state) == 9, "Expected nine raw damage");
        require(
            zombie.getHealth() == 11 && zombie.hurtResistantTime == 11 && zombie.weakAttempts == 1,
            "PC-013 must pass only three extra damage without refreshing protection");

        player.onGround = true;
        player.getEntityAttribute(SharedMonsterAttributes.attackDamage)
            .setBaseValue(3);
        zombie.hurtResistantTime = 10;
        zombie.setAbsorptionAmount(10);
        zombie.hitFrom(player, state);
        require(
            zombie.getHealth() == 10 && zombie.getAbsorptionAmount() == 6 && zombie.hurtResistantTime == 20,
            "Nonplayer must take the extra absorption debit at the half-window boundary");
        verifyPlayerAbsorption(player);

        state.changeExperience(2300, false, player.getHealth());
        player.getEntityAttribute(SharedMonsterAttributes.attackDamage)
            .setBaseValue(10);
        require(zombie.hitFrom(player, state) == 11, "Level twenty must grant ten percent on the raw attribute");
        require(
            player.playerNetServerHandler == null && !world.playerEntities.contains(player)
                && !world.loadedEntityList.contains(player)
                && !world.loadedEntityList.contains(zombie),
            "Fixture entities must remain disconnected and unspawned");
    }

    private static void verifyPlayerAbsorption(EntityPlayerMP player) {
        player.setAbsorptionAmount(10);
        HitRules.Window window = new HitRules.Window(player.hurtResistantTime, player.maxHurtResistantTime, 0);
        HitRules.Hit hit = HitRules.admit(3, HitRules.Kind.NORMAL, window, weak -> false);
        DamageResolution.Result result = DamageResolution
            .resolveUnarmored(hit, true, player.getHealth(), player.getAbsorptionAmount());
        player.setAbsorptionAmount(result.absorption);
        player.setHealth(result.health);
        player.hurtResistantTime = result.window.remaining;
        require(
            player.getHealth() == 5 && player.getAbsorptionAmount() == 7 && player.hurtResistantTime == 20,
            "PC-016 must debit three absorption and one health on the player");
    }

    private static final class Target extends EntityZombie {

        private int weakAttempts;

        Target(WorldServer world) {
            super(world);
        }

        float previousAmount() {
            return lastDamage;
        }

        float hitFrom(EntityPlayerMP player, PlayerState state) {
            float attack = (float) player.getEntityAttribute(SharedMonsterAttributes.attackDamage)
                .getAttributeValue();
            boolean critical = HitRules.isCritical(
                player.fallDistance,
                player.onGround,
                player.isOnLadder(),
                player.isInWater(),
                player.isPotionActive(Potion.blindness),
                player.ridingEntity != null);
            boolean weak = HitRules
                .isWeak(false, player.getHealth(), state.getSatiation(), state.getNutrition(), attack);
            int level = ProgressionRules.levelForRawXp(state.getRawXp(), player.capabilities.isCreativeMode);
            MeleeDamageRules.Inputs inputs = new MeleeDamageRules.Inputs(
                attack,
                0,
                level,
                critical,
                false,
                false,
                false,
                isEntityUndead(),
                false,
                false,
                false);
            float amount = MeleeDamageRules.calculate(inputs);
            HitRules.Window window = new HitRules.Window(hurtResistantTime, maxHurtResistantTime, lastDamage);
            HitRules.Kind kind = weak ? HitRules.Kind.WEAK : HitRules.Kind.NORMAL;
            HitRules.Hit hit = HitRules.admit(amount, kind, window, weakHit -> {
                if (weakHit) weakAttempts++;
                return false;
            });
            DamageResolution.Result result = DamageResolution
                .resolveUnarmored(hit, false, getHealth(), getAbsorptionAmount());
            setAbsorptionAmount(result.absorption);
            setHealth(result.health);
            hurtResistantTime = result.window.remaining;
            lastDamage = result.window.lastDamage;
            return amount;
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
