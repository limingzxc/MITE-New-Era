package com.github.limingzxc.mitenewera.livestock;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import com.github.limingzxc.mitenewera.content.EarlyContent;
import com.github.limingzxc.mitenewera.livestock.LivestockWaterRules.Source;
import com.github.limingzxc.mitenewera.world.time.SleepBridge;

/** ADV-016/017/019 and the ordinary sheep's unenchanted hunting branch. ForgeData travels with the animal. */
public final class SheepHunt {

    private static final String KEY = "miteneweraSheep";

    private SheepHunt() {}

    static LivestockWellness read(EntitySheep sheep) {
        NBTTagCompound data = sheep.getEntityData();
        if (!data.hasKey(KEY, 10)) {
            Random rng = sheep.getRNG();
            save(
                sheep,
                new LivestockWellness(
                    .8f + .2f * rng.nextFloat(),
                    .8f + .2f * rng.nextFloat(),
                    .8f + .2f * rng.nextFloat()));
        }
        NBTTagCompound tag = data.getCompoundTag(KEY);
        return new LivestockWellness(
            unit(tag.getFloat("food")),
            unit(tag.getFloat("water")),
            unit(tag.getFloat("freedom")));
    }

    private static float unit(float value) {
        return value >= 0 ? Math.min(1, value) : 0;
    }

    static void save(EntitySheep sheep, LivestockWellness state) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setFloat("food", state.getFood());
        tag.setFloat("water", state.getWater());
        tag.setFloat("freedom", state.getFreedom());
        sheep.getEntityData()
            .setTag(KEY, tag);
    }

    public static void tick(EntitySheep sheep) {
        World world = sheep.worldObj;
        if (world.isRemote || sheep.getClass() != EntitySheep.class || !sheep.isEntityAlive()) return;
        if (sheep.ticksExisted == 1) read(sheep);
        if (sheep.ticksExisted % 100 != 0) return;
        LivestockWellness before = read(sheep);
        int draw = sheep.getRNG()
            .nextInt(10);
        if (draw == 0) return;
        int x = MathHelper.floor_double(sheep.posX), y = MathHelper.floor_double(sheep.boundingBox.minY),
            z = MathHelper.floor_double(sheep.posZ);
        boolean food = false, water = false;
        for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= sheep.height; dy++) for (int dz = -1; dz <= 1; dz++) {
            int px = x + dx, py = y + dy, pz = z + dz;
            if (!world.blockExists(px, py, pz)) continue;
            Block block = world.getBlock(px, py, pz);
            if (block == Blocks.grass || block == Blocks.tallgrass) food = true;
            Source source;
            if (block == Blocks.water || block == Blocks.flowing_water) source = Source.WATER;
            else if (block == Blocks.snow_layer) source = Source.SNOW;
            else if (block == Blocks.snow) source = Source.SNOW_BLOCK;
            else if (block == Blocks.cauldron && world.getBlockMetadata(px, py, pz) > 0)
                source = Source.CAULDRON_WITH_WATER;
            else continue;
            boolean covered = world.isSideSolid(px, py + 1, pz, ForgeDirection.DOWN);
            water |= LivestockWaterRules.isDrinkable(
                dx,
                dy,
                dz,
                sheep.height,
                covered,
                covered,
                source,
                py + 1,
                sheep.posY + sheep.getEyeHeight());
        }
        boolean crowded = LivestockCrowdingRules.isCrowded(
            SleepBridge.outdoors(world, x, y, z),
            (a, b, c) -> world.getEntitiesWithinAABB(EntityLiving.class, sheep.boundingBox.expand(a, b, c))
                .size());
        LivestockWellnessCycle.Environment environment = new LivestockWellnessCycle.Environment(
            food,
            water,
            world.canLightningStrikeAt(x, y, z) || world.canLightningStrikeAt(x, y + 1, z),
            crowded);
        save(
            sheep,
            SheepWellnessCycleRules.step(before, 0, sheep.isChild(), environment, bound -> draw)
                .getWellness());
    }

    public static void drops(EntitySheep sheep) {
        Random rng = sheep.getRNG();
        boolean well = read(sheep).isWell();
        if (!sheep.getSheared() && !sheep.isBurning() && rng.nextInt(2) == 0)
            sheep.entityDropItem(new ItemStack(Blocks.wool, 1, sheep.getFleeceColor()), 0);
        if (well) {
            // Ordinary preset has no Butchering modifier. Both terms still consume their source draw.
            int chops = Math.max(1, rng.nextInt(2) + rng.nextInt(1));
            sheep.dropItem(sheep.isBurning() ? EarlyContent.COOKED_LAMB : EarlyContent.LAMB, chops);
        }
        if (rng.nextInt(2) == 0) sheep.dropItem(Items.leather, 1);
    }
}
