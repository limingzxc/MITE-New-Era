package com.github.limingzxc.mitenewera.player.progression;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.stats.StatBase;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.world.GameRules;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerPickupXpEvent;

import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/** PC-020/021. Unconnected players in a disposable world, with real spawned and reloaded experience orbs. */
public final class DeathExperienceHostCheck implements HostRuleCheck {

    private static final String OWNER = "MNEOrbOwner";
    private static final String OWNER_TAG = "mitenewera.deathOwner";

    @Override
    public String id() {
        return "E03-03-death-experience";
    }

    @Override
    public void verify(HostTestContext context) throws IOException {
        require(ProgressionBridge.isEnabled(), "Death XP check requires the progression bridge");
        require(context.getWorld() instanceof WorldServer, "Server world required");
        WorldServer world = (WorldServer) context.getWorld();
        require(world.getBlock(8, 249, 7) == Blocks.air && orbs(world).isEmpty(), "Expected an empty fixture area");
        GameRules rules = world.getGameRules();
        String loot = rules.getGameRuleStringValue("doMobLoot");
        String keep = rules.getGameRuleStringValue("keepInventory");
        try {
            rules.setOrCreateGameRule("doMobLoot", "true");
            rules.setOrCreateGameRule("keepInventory", "false");
            verifyRecovery(world, 1000, 1000, 0, 333);
            verifyRecovery(world, 19, 1, -1, 6);
            verifyRecovery(world, 98304, 1, 0, 32768);
            verifyCanceledSpawn(world);
            verifyNoDrop(world, -20, "negative XP");
            verifyNoDrop(world, 2, "fractional XP");
            verifyCanceledDeath(world);
            rules.setOrCreateGameRule("doMobLoot", "false");
            verifyNoDrop(world, 1000, "doMobLoot=false");
            rules.setOrCreateGameRule("doMobLoot", "true");
            rules.setOrCreateGameRule("keepInventory", "true");
            verifyNoDrop(world, 1000, "keepInventory=true");
            rules.setOrCreateGameRule("keepInventory", "false");
            verifyUnownedAndFallback(world);
        } finally {
            rules.setOrCreateGameRule("doMobLoot", loot);
            rules.setOrCreateGameRule("keepInventory", keep);
            clearOrbs(world);
        }
    }

    private static void verifyRecovery(WorldServer world, int xp, int lateChange, int respawn, int expected)
        throws IOException {
        SamplePlayer original = new SamplePlayer(world, OWNER);
        original.die(xp);
        original.addExperience(lateChange);
        require(original.rawXp() == xp + lateChange, "Late XP mutation was not exercised");
        original.finishDeath(world);
        List<EntityXPOrb> spawned = orbs(world);
        require(total(spawned) == expected, "Incorrect XP at tick 20 for " + xp);
        original.deathTime = 19;
        original.advanceDeath();
        require(orbs(world).equals(spawned), "Replaying death tick 20 generated another drop");

        SamplePlayer owner = new SamplePlayer(world, OWNER);
        owner.clonePlayer(original, false);
        require(owner.rawXp() == respawn && owner.experienceTotal == respawn, "Clone used late XP for " + xp);
        SamplePlayer other = new SamplePlayer(world, "MNEOrbOther");
        int score = owner.getScore();
        int received = 0;
        EntityXPOrb previous = null;
        for (EntityXPOrb source : spawned) {
            checkOwned(source);
            EntityXPOrb orb = reload(world, source);
            checkOwned(orb);
            require(source.xpValue == orb.xpValue, "Orb value changed on disk");
            reject(orb, other, "other player");
            if (previous == null) verifyPickupGuards(world, owner, orb);
            else {
                reject(orb, owner, "previous pickup cooldown");
                verifyConsumed(previous, owner);
            }
            orb.onCollideWithPlayer(owner);
            received += orb.xpValue;
            require(orb.isDead && owner.xpCooldown == 2, "Owner pickup must consume the orb and start cooldown");
            require(
                owner.rawXp() == respawn + received && owner.experienceTotal == owner.rawXp()
                    && owner.getScore() == score + received,
                "Owner pickup must update authority, projection and score exactly once");
            previous = orb;
        }
        require(previous != null, "Expected recovery orbs");
        verifyConsumed(previous, owner);
        require(received == expected && other.rawXp() == 0, "Wrong recovery total or recipient");
        clearOrbs(world);
    }

    private static void verifyConsumed(EntityXPOrb orb, SamplePlayer owner) {
        int xp = owner.rawXp();
        int score = owner.getScore();
        owner.xpCooldown = 0;
        orb.onCollideWithPlayer(owner);
        require(
            orb.isDead && owner.rawXp() == xp
                && owner.experienceTotal == xp
                && owner.getScore() == score
                && owner.xpCooldown == 0,
            "Consumed orb awarded twice");
    }

    private static void verifyPickupGuards(WorldServer world, SamplePlayer owner, EntityXPOrb orb) {
        orb.field_70532_c = 1;
        reject(orb, owner, "orb delay");
        orb.field_70532_c = 0;
        owner.xpCooldown = 1;
        reject(orb, owner, "player cooldown");
        owner.xpCooldown = 0;
        owner.setPosition(9.5, 248.25, 7.5);
        require(world.setBlock(8, 249, 7, Blocks.stone), "Could not place obstruction");
        try {
            require(!owner.canEntityBeSeen(orb), "Obstruction did not intersect the pickup ray");
            reject(orb, owner, "solid block");
        } finally {
            world.setBlockToAir(8, 249, 7);
        }
        owner.setPosition(7.5, 248.25, 7.5);
        require(owner.canEntityBeSeen(orb), "Pickup ray still blocked");
        CancelPickup cancel = new CancelPickup(orb);
        MinecraftForge.EVENT_BUS.register(cancel);
        try {
            reject(orb, owner, "canceled pickup");
            require(cancel.calls == 1, "Expected one Forge pickup event");
        } finally {
            MinecraftForge.EVENT_BUS.unregister(cancel);
        }
    }

    private static void reject(EntityXPOrb orb, SamplePlayer player, String reason) {
        int xp = player.rawXp();
        int score = player.getScore();
        int cooldown = player.xpCooldown;
        orb.onCollideWithPlayer(player);
        require(
            !orb.isDead && player.rawXp() == xp
                && player.experienceTotal == xp
                && player.getScore() == score
                && player.xpCooldown == cooldown,
            "Pickup changed state despite " + reason);
    }

    private static void verifyNoDrop(WorldServer world, int xp, String reason) {
        SamplePlayer player = new SamplePlayer(world, OWNER);
        player.die(xp);
        player.finishDeath(world);
        require(orbs(world).isEmpty(), "Unexpected XP drop for " + reason);
    }

    private static void verifyCanceledDeath(WorldServer world) {
        SamplePlayer player = new SamplePlayer(world, OWNER);
        CancelDeath cancel = new CancelDeath(player);
        MinecraftForge.EVENT_BUS.register(cancel);
        try {
            player.die(1000);
            require(cancel.calls == 1, "Expected one Forge death event");
        } finally {
            MinecraftForge.EVENT_BUS.unregister(cancel);
        }
        player.finishDeath(world);
        require(orbs(world).isEmpty(), "A canceled death still generated orbs");
    }

    private static void verifyCanceledSpawn(WorldServer world) {
        SamplePlayer player = new SamplePlayer(world, OWNER);
        CancelSecondOrb cancel = new CancelSecondOrb();
        MinecraftForge.EVENT_BUS.register(cancel);
        try {
            player.die(19);
            player.finishDeath(world);
            require(cancel.calls == 2, "Expected second orb rejection");
            for (EntityXPOrb orb : orbs(world)) require(orb.isDead, "Partial spawn remained claimable");
        } finally {
            MinecraftForge.EVENT_BUS.unregister(cancel);
            clearOrbs(world);
        }
    }

    private static void verifyUnownedAndFallback(WorldServer world) {
        SamplePlayer collector = new SamplePlayer(world, "MNEOrbOther");
        EntityXPOrb ordinary = new EntityXPOrb(world, 7.5, 248.25, 7.5, 3);
        require(world.spawnEntityInWorld(ordinary), "Could not spawn unowned orb");
        ordinary.onCollideWithPlayer(collector);
        require(ordinary.isDead && collector.rawXp() == 3 && collector.xpCooldown == 2, "Unowned pickup failed");
        clearOrbs(world);
        collector.xpCooldown = 0;
        EntityXPOrb extra = new EntityXPOrb(world, 7.5, 248.25, 7.5, 1);
        extra.getEntityData()
            .setInteger(OWNER_TAG, 0);
        reject(extra, collector, "malformed owner tag");
        extra.getEntityData()
            .removeTag(OWNER_TAG);
        collector.addExperience(Integer.MAX_VALUE - 3);
        reject(extra, collector, "raw XP overflow");

        String previous = System.setProperty(ProgressionBridge.ENABLE_PROPERTY, "false");
        try {
            SamplePlayer vanilla = new SamplePlayer(world, OWNER);
            vanilla.experienceLevel = 1;
            vanilla.die(0);
            vanilla.finishDeath(world);
            List<EntityXPOrb> ordinaryDrops = orbs(world);
            require(total(ordinaryDrops) == 7, "Vanilla level-one death XP was replaced");
            for (EntityXPOrb orb : ordinaryDrops) {
                require(
                    orb.xpOrbAge == 0 && !orb.getEntityData()
                        .hasKey(OWNER_TAG),
                    "Vanilla orb was marked as a death recovery orb");
            }
        } finally {
            if (previous == null) System.clearProperty(ProgressionBridge.ENABLE_PROPERTY);
            else System.setProperty(ProgressionBridge.ENABLE_PROPERTY, previous);
        }
    }

    private static EntityXPOrb reload(WorldServer world, EntityXPOrb source) throws IOException {
        NBTTagCompound saved = new NBTTagCompound();
        source.writeToNBT(saved);
        Path disk = Files.createTempFile("mne-orb-", ".dat");
        try {
            CompressedStreamTools.writeCompressed(saved, Files.newOutputStream(disk));
            world.removePlayerEntityDangerously(source);
            EntityXPOrb restored = new EntityXPOrb(world);
            restored.readFromNBT(CompressedStreamTools.readCompressed(Files.newInputStream(disk)));
            require(world.spawnEntityInWorld(restored), "Could not reinsert reloaded orb");
            return restored;
        } finally {
            Files.deleteIfExists(disk);
        }
    }

    private static void checkOwned(EntityXPOrb orb) {
        require(
            !orb.isDead && orb.xpOrbAge == -18000
                && OWNER.equals(
                    orb.getEntityData()
                        .getString(OWNER_TAG)),
            "Missing death owner or incorrect orb age");
    }

    private static List<EntityXPOrb> orbs(WorldServer world) {
        return world.getEntitiesWithinAABB(EntityXPOrb.class, AxisAlignedBB.getBoundingBox(6, 247, 6, 10, 251, 9));
    }

    private static int total(List<EntityXPOrb> orbs) {
        int result = 0;
        for (EntityXPOrb orb : orbs) {
            require(!orb.isDead && orb.xpValue > 0 && orb.xpValue <= Short.MAX_VALUE, "Invalid orb value");
            result += orb.xpValue;
        }
        return result;
    }

    private static void clearOrbs(WorldServer world) {
        for (EntityXPOrb orb : orbs(world)) world.removePlayerEntityDangerously(orb);
    }

    public static final class CancelSecondOrb {

        private int calls;

        @SubscribeEvent
        public void cancel(EntityJoinWorldEvent event) {
            if (event.entity instanceof EntityXPOrb && ++calls == 2) event.setCanceled(true);
        }
    }

    public static final class CancelDeath {

        private final SamplePlayer target;
        private int calls;

        private CancelDeath(SamplePlayer target) {
            this.target = target;
        }

        @SubscribeEvent
        public void cancel(LivingDeathEvent event) {
            if (event.entityLiving == target) {
                calls++;
                event.setCanceled(true);
            }
        }
    }

    public static final class CancelPickup {

        private final EntityXPOrb target;
        private int calls;

        private CancelPickup(EntityXPOrb target) {
            this.target = target;
        }

        @SubscribeEvent
        public void cancel(PlayerPickupXpEvent event) {
            if (event.orb == target) {
                calls++;
                if (calls == 1) target.onCollideWithPlayer(event.entityPlayer);
                event.setCanceled(true);
            }
        }
    }

    private static final class SamplePlayer extends EntityPlayerMP {

        private SamplePlayer(WorldServer world, String name) {
            super(
                MinecraftServer.getServer(),
                world,
                new GameProfile(UUID.randomUUID(), name),
                new ItemInWorldManager(world));
            setPosition(7.5, 248.25, 7.5);
        }

        @Override
        public void addStat(StatBase stat, int amount) {
            // Disconnected fixture players have no statistics channel.
        }

        private void die(int xp) {
            addExperience(xp);
            setHealth(0);
            onDeath(DamageSource.generic);
        }

        private void advanceDeath() {
            onDeathUpdate();
        }

        private void finishDeath(WorldServer world) {
            require(orbs(world).isEmpty(), "XP spawned on death");
            for (int i = 0; i < 19; i++) advanceDeath();
            require(deathTime == 19 && orbs(world).isEmpty(), "XP spawned before tick 20");
            advanceDeath();
            require(deathTime == 20 && isDead, "Host death update did not finish");
        }

        private int rawXp() {
            return PlayerStateModule.get(this)
                .getRawXp();
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
