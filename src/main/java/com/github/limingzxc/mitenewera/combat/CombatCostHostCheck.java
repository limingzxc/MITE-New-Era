package com.github.limingzxc.mitenewera.combat;

import java.util.UUID;

import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.stats.StatBase;
import net.minecraft.util.DamageSource;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.AttackEntityEvent;

import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.metabolism.FoodStatsBridge;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/** SURV-021: real Forge attack and player damage paths on unspawned, disconnected entities. */
public final class CombatCostHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "E02-02-combat-costs";
    }

    @Override
    public void verify(HostTestContext context) {
        require(context.getWorld() instanceof WorldServer, "Expected server world");
        require(FoodStatsBridge.isEnabled(), "Combat cost checks require B07");
        WorldServer world = (WorldServer) context.getWorld();
        SamplePlayer player = new SamplePlayer(world);
        require(player.getHeldItem() == null && player.playerNetServerHandler == null, "Expected offline empty hand");
        player.setPosition(0, 300, 0);
        player.onGround = true;
        player.resetFood(0);
        player.addExhaustion(0.25F);
        player.expect("unrelated exhaustion", 0, 0.25F);
        verifyAttacks(world, player, true);
        verifyDamage(player, true);

        player.capabilities.isCreativeMode = true;
        verifyExemption(world, player);
        player.capabilities.isCreativeMode = false;
        player.capabilities.disableDamage = true;
        verifyExemption(world, player);
        player.capabilities.disableDamage = false;
        player.resetFood(39.9F);
        player.attackTargetEntityWithCurrentItem(new Target(world));
        player.expect("hunger cap", 40, 0.25F);

        String previous = System.setProperty(FoodStatsBridge.ENABLE_PROPERTY, "false");
        try {
            require(!FoodStatsBridge.isEnabled(), "Expected vanilla fallback");
            player.resetFood(0);
            verifyAttacks(world, player, false);
            verifyDamage(player, false);
        } finally {
            if (previous == null) System.clearProperty(FoodStatsBridge.ENABLE_PROPERTY);
            else System.setProperty(FoodStatsBridge.ENABLE_PROPERTY, previous);
        }
        require(
            !world.playerEntities.contains(player) && !world.loadedEntityList.contains(player),
            "Player was spawned");
    }

    private static void verifyAttacks(WorldServer world, SamplePlayer player, boolean active) {
        Target cow = new Target(world);
        player.getEntityAttribute(SharedMonsterAttributes.attackDamage)
            .setBaseValue(0);
        player.attackTargetEntityWithCurrentItem(cow);
        require(cow.calls == 0, "Zero attack must not reach the target");
        player.expect("zero attack", 0, 0.25F);

        player.getEntityAttribute(SharedMonsterAttributes.attackDamage)
            .setBaseValue(1);
        CancelAttack cancel = new CancelAttack(player, cow);
        MinecraftForge.EVENT_BUS.register(cancel);
        try {
            player.attackTargetEntityWithCurrentItem(cow);
            require(cancel.called && cow.calls == 0, "Canceled attack reached damage handling");
            player.expect("canceled attack", 0, 0.25F);
        } finally {
            MinecraftForge.EVENT_BUS.unregister(cancel);
        }

        float initial = cow.getHealth();
        player.attackTargetEntityWithCurrentItem(cow);
        require(cow.calls == 1 && cow.getHealth() == initial - 1 && cow.hurtResistantTime > 0, "First hit failed");
        player.expect("first hit", active ? 0.3F : 0, active ? 0.25F : 0.55F);
        player.attackTargetEntityWithCurrentItem(cow);
        require(cow.calls == 2 && cow.getHealth() == initial - 1, "Protected attack must run without health loss");
        player.expect("protected hit", active ? 0.6F : 0, active ? 0.25F : 0.55F);
        require(!world.loadedEntityList.contains(cow), "Target was spawned");
    }

    private static void verifyDamage(SamplePlayer player, boolean active) {
        DamageSource source = new DamageSource("combatFixture") {

            @Override
            public float getHungerDamage() {
                return 0.125F;
            }
        };
        player.resetFood(0);
        float vanilla = active ? 0.25F : 0.55F;
        player.setHealth(6);
        player.setAbsorptionAmount(2);
        player.receive(source, 2);
        require(player.getAbsorptionAmount() == 0 && player.getHealth() == 6, "Expected complete host absorption");
        player.expect("absorbed", 0, vanilla);
        player.receive(source, 1);
        require(player.getHealth() == 5, "Expected one point of actual health loss");
        player.expect("one point", active ? 0.125F : 0, active ? vanilla : vanilla + 0.125F);
        player.setHealth(6);
        player.receive(source, 5);
        require(player.getHealth() == 1, "Expected five points of actual health loss");
        player.expect("five points", active ? 0.25F : 0, active ? vanilla : vanilla + 0.25F);
    }

    private static void verifyExemption(WorldServer world, SamplePlayer player) {
        player.resetFood(0);
        player.setHealth(6);
        Target cow = new Target(world);
        player.attackTargetEntityWithCurrentItem(cow);
        require(cow.calls == 1, "Exemption must still exercise attack processing");
        player.receive(DamageSource.cactus, 1);
        require(player.getHealth() == 5, "Exemption fixture must exercise the inner damage branch");
        player.expect("exempt", 0, 0.25F);
    }

    public static final class CancelAttack {

        private final SamplePlayer player;
        private final Target target;
        private boolean called;

        private CancelAttack(SamplePlayer player, Target target) {
            this.player = player;
            this.target = target;
        }

        @SubscribeEvent
        public void onAttack(AttackEntityEvent event) {
            if (event.entityPlayer == player && event.target == target) {
                called = true;
                event.setCanceled(true);
            }
        }
    }

    private static final class Target extends EntityCow {

        private int calls;

        private Target(WorldServer world) {
            super(world);
            setPosition(1, 300, 0);
        }

        @Override
        public boolean attackEntityFrom(DamageSource source, float amount) {
            calls++;
            return super.attackEntityFrom(source, amount);
        }

        @Override
        protected String getHurtSound() {
            return null;
        }
    }

    private static final class SamplePlayer extends EntityPlayerMP {

        private SamplePlayer(WorldServer world) {
            super(
                MinecraftServer.getServer(),
                world,
                new GameProfile(
                    UUID.randomUUID(),
                    "MNE-" + UUID.randomUUID()
                        .toString()
                        .substring(0, 8)),
                new ItemInWorldManager(world));
        }

        @Override
        public void addStat(StatBase stat, int amount) {
            // Keep scoreboard and player statistics out of this fixture.
        }

        private void receive(DamageSource source, float amount) {
            damageEntity(source, amount);
        }

        private void resetFood(float hunger) {
            PlayerStateModule.get(this)
                .setFoodState(5, 4, hunger, 1.25F, 0.25F, 0.125F);
        }

        private void expect(String label, float hunger, float exhaustion) {
            PlayerState state = PlayerStateModule.get(this);
            NBTTagCompound food = new NBTTagCompound();
            getFoodStats().writeNBT(food);
            float actual = food.getFloat("foodExhaustionLevel");
            require(state.getHunger() == hunger, label + " expected hunger " + hunger + ", got " + state.getHunger());
            require(actual == exhaustion, label + " expected exhaustion " + exhaustion + ", got " + actual);
            require(
                state.getSatiation() == 5 && state.getNutrition() == 4
                    && state.getNutritionOnlyHunger() == 1.25F
                    && state.getHealProgress() == 0.25F
                    && state.getStarveProgress() == 0.125F,
                label + " changed unrelated food state");
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
