package com.github.limingzxc.mitenewera.world.sleep;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.BlockBed;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.init.Blocks;
import net.minecraft.pathfinding.PathEntity;
import net.minecraft.pathfinding.PathPoint;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.Vec3;
import net.minecraft.world.WorldServer;

/** F04-03. Evaluate one existing zombie against one bed head on the server thread. */
final class SleepingMobPath {

    private SleepingMobPath() {}

    /** The caller owns the range and candidate selection. Do not interrupt on an unusable partial path. */
    static boolean approach(WorldServer world, EntityZombie mob, int x, int y, int z, int range) {
        if (range < 1 || range > 48) throw new IllegalArgumentException("Unsupported search radius");
        if (mob.worldObj != world || !mob.isEntityAlive()
            || !world.blockExists(x, y, z)
            || world.getBlock(x, y, z) != Blocks.bed
            || !BlockBed.isBlockHeadOfBed(world.getBlockMetadata(x, y, z))
            || mob.getDistanceSq(x + .5, y, z + .5) > range * range) return false;
        // World.getEntityPathToXYZ constructs a ChunkCache with an eight-block margin.
        if (!world.doChunksNearChunkExist((int) Math.floor(mob.posX), y, (int) Math.floor(mob.posZ), range + 8)) {
            return false;
        }
        PathEntity path = world.getEntityPathToXYZ(mob, x, y, z, range, false, false, true, false);
        if (path == null || path.getFinalPathPoint() == null) return false;
        PathPoint end = path.getFinalPathPoint();
        int index = SleepPath.arrival(
            path.getCurrentPathLength(),
            (long) end.xCoord - x,
            (long) end.yCoord - y,
            (long) end.zCoord - z,
            i -> {
                PathPoint p = path.getPathPointFromIndex(i);
                Vec3 eye = Vec3.createVectorHelper(p.xCoord + .5, p.yCoord + mob.getEyeHeight(), p.zCoord + .5);
                return world.rayTraceBlocks(eye, Vec3.createVectorHelper(x + .5, y + .75, z + .5)) == null;
            });
        if (index < 0) return false;
        PathPoint point = path.getPathPointFromIndex(index);
        double top = supportTop(world, mob, point);
        if (Double.isNaN(top)) return false;
        double centerX = point.xCoord + .5;
        double centerZ = point.zCoord + .5;
        AxisAlignedBB arrival = mob.boundingBox
            .getOffsetBoundingBox(centerX - mob.posX, top - mob.boundingBox.minY, centerZ - mob.posZ);
        if (!world.getCollidingBoundingBoxes(mob, arrival)
            .isEmpty()) return false;
        mob.setPosition(centerX, top, centerZ);
        mob.getNavigator()
            .clearPathEntity();
        return true;
    }

    private static double supportTop(WorldServer world, EntityZombie mob, PathPoint point) {
        int x = point.xCoord;
        int y = point.yCoord - 1;
        int z = point.zCoord;
        List<AxisAlignedBB> boxes = new ArrayList<>();
        AxisAlignedBB column = AxisAlignedBB.getBoundingBox(x + .49, y, z + .49, x + .51, y + 1, z + .51);
        world.getBlock(x, y, z)
            .addCollisionBoxesToList(world, x, y, z, column, boxes, mob);
        if (boxes.isEmpty()) return Double.NaN;
        double top = y;
        for (AxisAlignedBB box : boxes) top = Math.max(top, box.maxY);
        return top;
    }
}
