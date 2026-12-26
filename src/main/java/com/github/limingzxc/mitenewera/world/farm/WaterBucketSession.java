package com.github.limingzxc.mitenewera.world.farm;

import java.util.Arrays;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.world.WorldServer;

import com.github.limingzxc.mitenewera.world.farm.SoilCareRules.Outcome;
import com.github.limingzxc.mitenewera.world.farm.SoilCareRules.Plan;
import com.github.limingzxc.mitenewera.world.farm.SoilCareRules.WaterSource;

/** FARM-002 and W-A18. One server-owned session per fixture player, used on the world thread only. */
final class WaterBucketSession {

    enum Status {
        WATERED,
        EVAPORATED,
        SATURATED,
        INVALID_SOIL,
        INVALID_BUCKET,
        STALE,
        REPLAY,
        WRITE_FAILED
    }

    static final class Request {

        private final WaterBucketSession owner;
        private final long sequence;
        private final WorldServer world;
        private final int x, y, z, slot;
        private final ItemStack bucket;
        private final boolean validBucket;
        private final int[] soil;

        private Request(WaterBucketSession owner, long sequence, int x, int y, int z) {
            this.owner = owner;
            this.sequence = sequence;
            this.x = x;
            this.y = y;
            this.z = z;
            EntityPlayerMP player = owner.player;
            world = (WorldServer) player.worldObj;
            slot = player.inventory.currentItem;
            bucket = player.getHeldItem();
            validBucket = eligible(player, bucket);
            soil = sample();
        }

        private int[] sample() {
            if (y < 0 || y >= world.getHeight()
                || x <= -30000000
                || x >= 29999999
                || z <= -30000000
                || z >= 29999999
                || !world.checkChunksExist(x - 1, y, z - 1, x + 1, y, z + 1)) return null;
            int[] result = new int[9];
            for (int dx = -1; dx <= 1; ++dx) {
                for (int dz = -1; dz <= 1; ++dz) {
                    result[index(dx, dz)] = world.getBlock(x + dx, y, z + dz) == Blocks.farmland
                        ? world.getBlockMetadata(x + dx, y, z + dz)
                        : -1;
                }
            }
            return result;
        }

        private static int index(int dx, int dz) {
            return (dx + 1) * 3 + dz + 1;
        }
    }

    private final EntityPlayerMP player;
    private long lastSequence;

    WaterBucketSession(EntityPlayerMP player) {
        this.player = player;
    }

    Request prepare(long sequence, int x, int y, int z) {
        return new Request(this, sequence, x, y, z);
    }

    Status commit(Request request) {
        if (request.owner != this) return Status.STALE;
        if (request.sequence <= lastSequence) return Status.REPLAY;
        // Claim even rejected attempts so they cannot become valid after swapping items or changing the field.
        lastSequence = request.sequence;
        if (!request.validBucket) return Status.INVALID_BUCKET;
        if (request.soil == null || request.soil[4] == -1) return Status.INVALID_SOIL;
        if (player.worldObj != request.world || player.inventory.currentItem != request.slot
            || player.getHeldItem() != request.bucket
            || !eligible(player, request.bucket)
            || !Arrays.equals(request.soil, request.sample())) return Status.STALE;

        Plan plan = SoilCareRules.water(
            (dx, dy, dz) -> request.soil[Request.index(dx, dz)],
            WaterSource.BUCKET,
            request.world.provider.dimensionId == -1);
        if (plan.outcome == Outcome.NO_MOISTURE_CHANGE) return Status.SATURATED;
        if (plan.outcome != Outcome.WATERED && plan.outcome != Outcome.EVAPORATED) return Status.INVALID_SOIL;
        ItemStack empty = new ItemStack(Items.bucket);
        boolean applied = SoilCareRules.applyWater(
            plan,
            (dx, dz, value) -> request.world
                .setBlockMetadataWithNotify(request.x + dx, request.y, request.z + dz, value, 2));
        if (!applied) return Status.WRITE_FAILED;
        player.inventory.setInventorySlotContents(request.slot, empty);
        player.inventory.markDirty();
        return plan.outcome == Outcome.EVAPORATED ? Status.EVAPORATED : Status.WATERED;
    }

    private static boolean eligible(EntityPlayerMP player, ItemStack stack) {
        return !player.isDead && !player.capabilities.isCreativeMode
            && stack != null
            && stack.getItem() == Items.water_bucket
            && stack.stackSize == 1
            && stack.getItemDamage() == 0
            && !stack.hasTagCompound();
    }
}
