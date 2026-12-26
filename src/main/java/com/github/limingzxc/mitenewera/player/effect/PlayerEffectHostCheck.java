package com.github.limingzxc.mitenewera.player.effect;

import java.util.UUID;

import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.DamageSource;
import net.minecraft.util.IChatComponent;
import net.minecraft.world.WorldServer;

import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.metabolism.FoodStatsBridge;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

/** Exercise the actual PotionEffect.onUpdate call and Forge damage path. */
public final class PlayerEffectHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "B05-02-player-effect-ticks";
    }

    @Override
    public void verify(HostTestContext context) {
        require(context.getWorld() instanceof WorldServer && FoodStatsBridge.isEnabled(), "Expected server metabolism");
        WorldServer world = (WorldServer) context.getWorld();
        checkPoison(world);
        checkOtherEffects(world);
        checkHunger(world);
        checkControls(world);
    }

    private static void checkPoison(WorldServer world) {
        Subject player = new Subject(world);
        PotionEffect poison = new PotionEffect(Potion.poison.id, 101, 0);
        require(poison.onUpdate(player) && poison.getDuration() == 100 && player.hits == 0, "Poison at 101");
        require(poison.onUpdate(player) && poison.getDuration() == 99, "Poison duration");
        player.expectDamage(DamageSource.magic);
        for (int i = 0; i < 99; i++) {
            require(poison.onUpdate(player) == (i < 98), "Early or late expiry");
        }
        require(player.hits == 1 && !poison.onUpdate(player) && poison.getDuration() == 0, "Extra poison tick");
        Subject stronger = new Subject(world);
        new PotionEffect(Potion.poison.id, 50, 1).onUpdate(stronger);
        stronger.expectDamage(DamageSource.magic);
        Subject lethal = new Subject(world);
        lethal.setHealth(1);
        require(!new PotionEffect(Potion.poison.id, 1, 7).onUpdate(lethal), "Last tick still active");
        require(lethal.hits == 1 && lethal.deaths == 1 && lethal.getHealth() == 0, "One-health poison was not lethal");

        Subject merged = new Subject(world);
        merged.addPotionEffect(new PotionEffect(Potion.poison.id, 100, 1));
        merged.addPotionEffect(new PotionEffect(Potion.poison.id, 80, 1));
        require(
            merged.getActivePotionEffect(Potion.poison)
                .getDuration() == 100,
            "Equal poison shortened");
        merged.addPotionEffect(new PotionEffect(Potion.poison.id, 20, 2));
        PotionEffect current = merged.getActivePotionEffect(Potion.poison);
        require(current.getDuration() == 20 && current.getAmplifier() == 2, "Higher poison did not replace");
    }

    private static void checkOtherEffects(WorldServer world) {
        Subject player = new Subject(world);
        PotionEffect wither = new PotionEffect(Potion.wither.id, 41, 0);
        wither.onUpdate(player);
        require(player.hits == 0, "Wither at 41");
        wither.onUpdate(player);
        player.expectDamage(DamageSource.wither);
        PotionEffect regen = new PotionEffect(Potion.regeneration.id, 51, 0);
        PlayerState state = PlayerStateModule.getOrCreate(player);
        float before = state.getHunger();
        regen.onUpdate(player);
        require(player.heals == 0, "Regeneration at 51");
        regen.onUpdate(player);
        new PotionEffect(Potion.regeneration.id, 25, 1).onUpdate(player);
        require(
            player.heals == 1 && player.getHealth() == player.getMaxHealth() && state.getHunger() == before,
            "Regeneration must heal once without extra hunger");
    }

    private static void checkHunger(WorldServer world) {
        EntityPlayerMP player = new EntityPlayerMP(
            MinecraftServer.getServer(),
            world,
            new GameProfile(UUID.randomUUID(), "MNEHunger"),
            new ItemInWorldManager(world));
        PlayerState state = PlayerStateModule.getOrCreate(player);
        state.setFoodState(5, 4, 0, 1, 0, 0);
        NBTTagCompound before = food(player);
        PotionEffect hunger = new PotionEffect(Potion.hunger.id, 2, 1);
        require(hunger.onUpdate(player) && state.getHunger() == .05f, "First hunger tick");
        require(!hunger.onUpdate(player) && state.getHunger() == .1f, "Final hunger tick");
        player.capabilities.disableDamage = true;
        new PotionEffect(Potion.hunger.id, 1, 0).onUpdate(player);
        require(
            state.getHunger() == .1f && state.getNutritionOnlyHunger() == 1 && food(player).equals(before),
            "Hunger bypassed exemption or duplicated exhaustion");
    }

    private static NBTTagCompound food(EntityPlayer player) {
        NBTTagCompound tag = new NBTTagCompound();
        player.getFoodStats()
            .writeNBT(tag);
        return tag;
    }

    private static void checkControls(WorldServer world) {
        EntityCow cow = new EntityCow(world);
        float health = cow.getHealth();
        new PotionEffect(Potion.poison.id, 75, 0).onUpdate(cow);
        require(cow.getHealth() == health - 1, "Non-player poison changed");
        Subject player = new Subject(world);
        String previous = System.setProperty(FoodStatsBridge.ENABLE_PROPERTY, "false");
        try {
            new PotionEffect(Potion.poison.id, 75, 0).onUpdate(player);
            player.expectDamage(DamageSource.magic);
            player.setHealth(1);
            new PotionEffect(Potion.poison.id, 100, 0).onUpdate(player);
            require(player.hits == 1 && player.getHealth() == 1, "Disabled poison changed");
        } finally {
            if (previous == null) System.clearProperty(FoodStatsBridge.ENABLE_PROPERTY);
            else System.setProperty(FoodStatsBridge.ENABLE_PROPERTY, previous);
        }
    }

    private static final class Subject extends EntityPlayer {

        private int hits;
        private int heals;
        private int deaths;
        private DamageSource source;

        Subject(WorldServer world) {
            super(world, new GameProfile(UUID.randomUUID(), "MNEEffects"));
            setPosition(6.5, 250, 6.5);
            setHealth(getMaxHealth());
        }

        @Override
        public boolean attackEntityFrom(DamageSource damage, float amount) {
            hits++;
            source = damage;
            require(amount == 1, "Wrong effect damage amount");
            return super.attackEntityFrom(damage, amount);
        }

        @Override
        public void heal(float amount) {
            heals++;
            super.heal(amount);
        }

        @Override
        public void onDeath(DamageSource damage) {
            deaths++;
            super.onDeath(damage);
        }

        void expectDamage(DamageSource expected) {
            require(
                hits == 1 && source == expected && getHealth() == getMaxHealth() - 1,
                "Unexpected hits=" + hits + " health=" + getHealth() + " source=" + source);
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
