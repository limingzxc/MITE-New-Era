package com.github.limingzxc.mitenewera.world.spawn;

import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.world.WorldServer;

import com.github.limingzxc.mitenewera.world.spawn.SpawnBudgetRules.Layer;
import com.github.limingzxc.mitenewera.world.time.WorldClock;
import com.github.limingzxc.mitenewera.world.time.WorldClockSnapshot;

/** Read-only server-side counts for one pass. Unavailable player roles and proximity are caller inputs. */
final class SpawnPopulation {

    private final WorldServer world;
    private final WorldClockSnapshot clock;
    private final SpawnWindowRules.Window window = new SpawnWindowRules.Window();
    private final int deep;
    private final int shallow;

    SpawnPopulation(WorldServer world) {
        this.world = world;
        clock = WorldClock.read(world);
        int low = 0;
        int high = 0;
        for (Object entry : world.loadedEntityList) {
            if (!(entry instanceof IMob)) continue;
            Entity mob = (Entity) entry;
            if (!mob.isEntityAlive()) continue;
            if (SpawnBudgetRules.layerAt(mob.posY) == Layer.DEEP) low++;
            else high++;
        }
        deep = low;
        shallow = high;
    }

    boolean include(EntityPlayer player, boolean ghost, boolean excludedCompetitor, float strongholdProximity) {
        if (player.worldObj != world) throw new IllegalArgumentException("Wrong dimension for player");
        int limit = SpawnWindowRules.densityLimit(
            clock.getDimensionId() == 0,
            MathHelper.floor_double(player.boundingBox.minY),
            clock.isBloodMoon(true),
            !clock.isDaytime() && clock.getMoonPhase() == 0,
            strongholdProximity);
        int horizontal = SpawnWindowRules.HORIZONTAL_EXPANSION;
        AxisAlignedBB area = player.boundingBox.expand(horizontal, SpawnWindowRules.VERTICAL_EXPANSION, horizontal);
        int nearby = 0;
        for (Object entry : world.getEntitiesWithinAABB(IMob.class, area)) {
            if (((Entity) entry).isEntityAlive()) nearby++;
        }
        if (!SpawnWindowRules.eligible(ghost, excludedCompetitor, player.isDead, player.getHealth(), nearby, limit)) {
            return false;
        }
        window.include(player.posX, player.posZ);
        return true;
    }

    int eligibleChunks() {
        return window.size();
    }

    int candidates() {
        return window.candidateCount();
    }

    int count(Layer layer) {
        return layer == Layer.DEEP ? deep : shallow;
    }

    boolean hasRoom(Layer layer) {
        return layer.hasRoom(eligibleChunks(), count(layer));
    }
}
