package com.github.limingzxc.mitenewera.world.time;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.pathfinding.PathEntity;
import net.minecraft.pathfinding.PathPoint;
import net.minecraft.potion.Potion;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.metabolism.FoodStatsBridge;
import com.github.limingzxc.mitenewera.world.time.SleepRules.Denial;

/** WorldServer owns time and FoodStats remains the only survival simulation during a skip. */
public final class SleepBridge {

    private SleepBridge() {}

    public static boolean enabled(World world) {
        return !world.isRemote && world.provider.isSurfaceWorld() && FoodStatsBridge.isEnabled();
    }

    private static boolean passable(World world, int x, int y, int z) {
        if (!world.blockExists(x, y, z)) return false;
        Block b = world.getBlock(x, y, z);
        return !b.getMaterial()
            .isLiquid() && b.getCollisionBoundingBoxFromPool(world, x, y, z) == null;
    }

    /** Look for an open route to precipitation at bed height and in both clear layers above it. */
    public static boolean outdoors(World world, int x, int y, int z) {
        if (world.provider.hasNoSky) return false;
        for (int h = y; h <= y + 2; h++) {
            if (h > y && !passable(world, x, h, z)) break;
            if (world.getPrecipitationHeight(x, z) <= h) return true;
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                if (Math.abs(dx) + Math.abs(dz) != 1) continue;
                for (int distance = 1; distance <= 3; distance++) {
                    int px = x + distance * dx, pz = z + distance * dz;
                    if (!passable(world, px, h, pz)) break;
                    if (world.getPrecipitationHeight(px, pz) <= h) return true;
                    if (distance < 3) for (int sign : new int[] { -1, 1 }) {
                        int sideX = px + sign * dz, sideZ = pz + sign * dx;
                        if (passable(world, sideX, h, sideZ) && world.getPrecipitationHeight(sideX, sideZ) <= h)
                            return true;
                    }
                }
            }
        }
        return false;
    }

    public static boolean threat(World world, int x, int y, int z, int radius, boolean pursue) {
        for (Object obj : world.getEntitiesWithinAABB(
            EntityLiving.class,
            AxisAlignedBB.getBoundingBox(x - radius, y - 5, z - radius, x + radius, y + 5, z + radius))) {
            if (!(obj instanceof IMob)) continue;
            EntityLiving mob = (EntityLiving) obj;
            if (!mob.isEntityAlive()) continue;
            PathEntity path = mob.getNavigator()
                .getPathToXYZ(x, y, z);
            PathPoint end = path == null ? null : path.getFinalPathPoint();
            if (end == null || Math.abs(end.xCoord - x) > 1
                || Math.abs(end.yCoord - y) > 1
                || Math.abs(end.zCoord - z) > 1) continue;
            if (!pursue || mob.getNavigator()
                .setPath(path, 1)) return true;
        }
        return false;
    }

    public static Denial admission(EntityPlayer player, int x, int y, int z) {
        World world = player.worldObj;
        return SleepRules.admission(
            threat(world, x, y, z, 8, false),
            outdoors(world, x, y, z),
            PlayerStateModule.get(player)
                .getNutrition(),
            passable(world, x, y + 1, z),
            player.isPotionActive(Potion.poison),
            false);
    }

    public static void hint(EntityPlayer player, Denial reason) {
        player.addChatMessage(new ChatComponentTranslation("mne.sleep." + reason.name()));
    }

    public static boolean mustWake(EntityPlayer player) {
        ChunkCoordinates bed = player.playerLocation;
        if (bed == null || !player.isEntityAlive()) return true;
        if (PlayerStateModule.get(player)
            .getNutrition() == 0) {
            hint(player, Denial.STARVING);
            return true;
        }
        if (threat(player.worldObj, bed.posX, bed.posY, bed.posZ, 8, false)) {
            hint(player, Denial.HOSTILE);
            return true;
        }
        return false;
    }

    public static boolean maySleep(World world) {
        int living = 0, inBed = 0;
        for (Object obj : world.playerEntities) {
            EntityPlayer p = (EntityPlayer) obj;
            if (!p.isEntityAlive()) continue;
            living++;
            if (p.isPlayerSleeping()) inBed++;
        }
        WorldClockSnapshot now = WorldClock.read(world);
        return SleepRules.window(now.getAdjustedTimeOfDay(), now.isBloodMoon(false), living, inBed);
    }

    public static void tick(WorldServer world) {
        if (!maySleep(world)) return;
        List<EntityPlayer> group = new ArrayList<>();
        for (Object obj : world.playerEntities) {
            EntityPlayer p = (EntityPlayer) obj;
            if (!p.isEntityAlive()) continue;
            if (!p.isPlayerFullyAsleep()) return;
            if (mustWake(p)) {
                p.wakeUpPlayer(true, true, false);
                return;
            }
            group.add(p);
        }
        if (world.getGameRules()
            .getGameRuleBooleanValue("doDaylightCycle"))
            advance(
                world,
                group,
                SleepRules.tillSunrise(
                    WorldClock.read(world)
                        .getAdjustedTimeOfDay()),
                world.rand);
        for (EntityPlayer p : group) if (p.isPlayerSleeping()) p.wakeUpPlayer(false, true, false);
    }

    static int advance(WorldServer world, List<EntityPlayer> group, int requested, Random random) {
        if (group.isEmpty()) return 0;
        int elapsed = SleepRules.simulate(requested, new SleepRules.Night() {

            @Override
            public boolean feedEveryone() {
                boolean keep = true;
                for (EntityPlayer p : group) {
                    if (!p.isEntityAlive() || !p.isPlayerSleeping() || p.worldObj != world) {
                        keep = false;
                        continue;
                    }
                    p.getFoodStats()
                        .onUpdate(p);
                    if (!PlayerStateModule.get(p)
                        .hasFoodEnergy()) {
                        if (p.isPlayerSleeping()) p.wakeUpPlayer(true, true, false);
                        hint(p, Denial.STARVING);
                        keep = false;
                    }
                    if (!p.isPlayerSleeping() || !p.isEntityAlive()) keep = false;
                }
                return keep;
            }

            @Override
            public boolean encounter() {
                if (random.nextInt(1000) != 0) return false;
                EntityPlayer p = group.get(random.nextInt(group.size()));
                ChunkCoordinates bed = p.playerLocation;
                if (bed == null || !threat(world, bed.posX, bed.posY, bed.posZ, 32, true)) return false;
                p.wakeUpPlayer(true, true, false);
                hint(p, Denial.HOSTILE);
                return true;
            }
        });
        world.getWorldInfo()
            .incrementTotalWorldTime(world.getTotalWorldTime() + elapsed);
        world.getWorldInfo()
            .setWorldTime(world.getWorldTime() + elapsed);
        if (elapsed >= 1000)
            for (EntityPlayer p : group) if (p.isEntityAlive() && p.isPlayerSleeping()) p.clearActivePotions();
        return elapsed;
    }
}
