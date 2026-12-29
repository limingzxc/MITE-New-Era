package com.github.limingzxc.mitenewera.player.progression;

import static com.github.limingzxc.mitenewera.testing.SurvivalFixture.require;

import java.util.UUID;

import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerPickupXpEvent;

import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.github.limingzxc.mitenewera.testing.SurvivalFixture;
import com.mojang.authlib.GameProfile;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

public final class RespawnHostCheck
    implements com.github.limingzxc.mitenewera.testing.HostRuleTestRunner.AlternateRules {

    @Override
    public String id() {
        return "E03-01-respawn-awards";
    }

    private static final class Life extends EntityPlayerMP {

        Life(WorldServer world, String name) {
            super(
                MinecraftServer.getServer(),
                world,
                new GameProfile(UUID.randomUUID(), name),
                new ItemInWorldManager(world));
        }

        void die() {
            setHealth(0);
            deathTime = 19;
            onDeathUpdate();
        }
    }

    private boolean cancel;
    private int attempts;

    @SubscribeEvent
    public void pickup(PlayerPickupXpEvent event) {
        if (cancel) event.setCanceled(true);
        if (++attempts == 1) event.orb.onCollideWithPlayer(event.entityPlayer);
    }

    @Override
    public void verify(HostTestContext context) {
        try (SurvivalFixture f = new SurvivalFixture(context)) {
            String oldKeep = f.world.getGameRules()
                .getGameRuleStringValue("keepInventory");
            String oldLoot = f.world.getGameRules()
                .getGameRuleStringValue("doMobLoot");
            try {
                f.world.getGameRules()
                    .setOrCreateGameRule("keepInventory", "false");
                f.world.getGameRules()
                    .setOrCreateGameRule("doMobLoot", "true");
                String name = f.player.getCommandSenderName();
                Life life = new Life(f.world, name);
                life.setPosition(f.player.posX, f.player.posY, f.player.posZ);
                life.addExperience(1000);
                life.die();
                require(f.orbs == 333 && !f.awards.isEmpty(), "PC-021 one third at tick 20");
                f.player.clonePlayer(life, false);
                require(
                    f.state.getRawXp() == 0 && f.state.getHunger() == 0 && f.state.getNutrition() == 6,
                    "Fresh high XP life");
                Life stranger = new Life(f.world, "MNEVisitor");
                stranger.setPosition(f.player.posX, f.player.posY, f.player.posZ);
                MinecraftForge.EVENT_BUS.register(this);
                try {
                    int expected = 0;
                    for (EntityXPOrb award : f.awards) {
                        NBTTagCompound saved = new NBTTagCompound();
                        award.writeToNBT(saved);
                        EntityXPOrb orb = new EntityXPOrb(f.world);
                        orb.readFromNBT(saved);
                        require(orb.xpOrbAge == -18000, "Lost owner age on disk");
                        orb.onCollideWithPlayer(stranger);
                        require(
                            !orb.isDead && PlayerStateModule.get(stranger)
                                .getRawXp() == 0,
                            "Stranger claimed death award");
                        cancel = true;
                        attempts = 0;
                        f.player.xpCooldown = 0;
                        orb.onCollideWithPlayer(f.player);
                        require(
                            !orb.isDead && f.state.getRawXp() == expected && attempts == 1,
                            "Cancelled/reentrant award committed");
                        cancel = false;
                        f.player.xpCooldown = 1;
                        orb.onCollideWithPlayer(f.player);
                        require(!orb.isDead && attempts == 1, "Cooldown ignored");
                        f.player.xpCooldown = 0;
                        orb.onCollideWithPlayer(f.player);
                        expected += orb.getXpValue();
                        require(
                            orb.isDead && f.state.getRawXp() == expected && f.player.xpCooldown == 2,
                            "Owner pickup missing");
                        f.player.xpCooldown = 0;
                        orb.onCollideWithPlayer(f.player);
                        require(f.state.getRawXp() == expected && f.client.getRawXp() == expected, "Dead orb replay");
                    }
                    require(expected == 333, "Wrong total recovered");
                } finally {
                    MinecraftForge.EVENT_BUS.unregister(this);
                }
                for (int[] pair : new int[][] { { 0, -20 }, { 19, -1 }, { 20, 0 }, { 650, 0 }, { -790, -800 } }) {
                    Life source = new Life(f.world, name);
                    source.addExperience(pair[0]);
                    f.player.clonePlayer(source, false);
                    require(
                        f.state.getRawXp() == pair[1] && f.player.experienceTotal == pair[1],
                        "PC-020 signed debt " + pair[0]);
                }
                for (boolean keep : new boolean[] { false, true }) {
                    f.world.getGameRules()
                        .setOrCreateGameRule("keepInventory", Boolean.toString(keep));
                    f.world.getGameRules()
                        .setOrCreateGameRule("doMobLoot", Boolean.toString(keep));
                    Life noDrops = new Life(f.world, name);
                    noDrops.setPosition(f.player.posX, f.player.posY, f.player.posZ);
                    noDrops.addExperience(750);
                    noDrops.die();
                    require(f.orbs == 333, "Death ignored loot or keepInventory");
                    f.player.clonePlayer(noDrops, false);
                    require(f.state.getRawXp() == (keep ? 750 : 0), "Keep inventory projection");
                }
            } finally {
                f.world.getGameRules()
                    .setOrCreateGameRule("keepInventory", oldKeep);
                f.world.getGameRules()
                    .setOrCreateGameRule("doMobLoot", oldLoot);
            }
        }
    }
}
