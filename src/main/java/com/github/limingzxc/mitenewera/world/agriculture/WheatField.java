package com.github.limingzxc.mitenewera.world.agriculture;

import java.util.ArrayList;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.BlockBush;
import net.minecraft.block.BlockCrops;
import net.minecraft.block.BlockStem;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.EntitySlime;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;

import com.github.limingzxc.mitenewera.content.EarlyContent;
import com.github.limingzxc.mitenewera.world.agriculture.FarmlandHydration.Source;
import com.github.limingzxc.mitenewera.world.agriculture.WheatRules.Change;
import com.github.limingzxc.mitenewera.world.time.WorldClock;

/** Center is the farmland, not the crop. All mutation runs on the simulation thread. */
public final class WheatField implements WheatRules.Field {

    private final World world;
    private final int x, y, z;

    public WheatField(World world, int x, int y, int z) {
        this.world = world;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    private Block block(int dx, int dy, int dz) {
        return world.blockExists(x + dx, y + dy, z + dz) ? world.getBlock(x + dx, y + dy, z + dz) : Blocks.air;
    }

    public boolean wheat(int dx, int dz) {
        return block(dx, 1, dz) == Blocks.wheat;
    }

    public int soil(int dx, int dz) {
        return block(dx, 0, dz) == Blocks.farmland ? world.getBlockMetadata(x + dx, y, z + dz) : -1;
    }

    private boolean water() {
        return FarmlandHydration.hasNearbyWater((dx, dy, dz) -> {
            Block b = block(dx, dy, dz);
            if (b.getMaterial() == Material.water) return Source.WATER;
            if (b == Blocks.snow_layer) return Source.SNOW_LAYER;
            if (b == Blocks.snow) return Source.SNOW_BLOCK;
            return b == Blocks.ice ? Source.ICE : Source.NONE;
        });
    }

    public void tend(Random random) {
        int before = soil(0, 0);
        if (world.isRemote || before < 0) return;
        BiomeGenBase biome = world.getBiomeGenForCoords(x, z);
        boolean hydrated = water();
        boolean rain = !hydrated && world.canLightningStrikeAt(x, y + 1, z);
        int after = WheatRules.weather(before, hydrated, rain, biome.temperature, biome.isHighHumidity(), random);
        if (after != before) {
            world.setBlockMetadataWithNotify(x, y, z, after, 2);
            return;
        }
        if (rain || hydrated || (after & 7) != 0 || !world.isAirBlock(x, y + 1, z)) return;
        for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) {
            Block b = block(i, 1, j);
            if (b instanceof BlockCrops || b instanceof BlockStem || b == EarlyContent.DEAD_WHEAT) return;
        }
        world.setBlock(x, y, z, Blocks.dirt);
    }

    public void fall(Entity entity, float distance) {
        if (world.isRemote || entity instanceof EntitySlime || world.rand.nextFloat() >= distance - .5f) return;
        if (wheat(0, 0) || block(0, 1, 0) == EarlyContent.DEAD_WHEAT) world.setBlockToAir(x, y + 1, z);
        if (soil(0, 0) == 0 && (entity instanceof EntityPlayer || world.getGameRules()
            .getGameRuleBooleanValue("mobGriefing"))) world.setBlock(x, y, z, Blocks.dirt);
    }

    public void grow(Random random) {
        if (world.isRemote || !wheat(0, 0)) return;
        int meta = world.getBlockMetadata(x, y + 1, z);
        if (soil(0, 0) < 0) {
            if (meta == 0) Blocks.wheat.dropBlockAsItem(world, x, y + 1, z, meta, 0);
            world.setBlockToAir(x, y + 1, z);
            return;
        }
        BiomeGenBase biome = world.getBiomeGenForCoords(x, z);
        float rate = WheatRules.growth(this, biome.temperature);
        boolean blood = WorldClock.read(world)
            .isBloodMoon(true);
        boolean exposed = blood && !MinecraftServer.getServer()
            .isDedicatedServer() && com.github.limingzxc.mitenewera.world.time.SleepBridge.outdoors(world, x, y + 1, z);
        Change change = WheatRules.tick(
            meta,
            rate,
            rate == 0 && water(),
            biome.temperature,
            biome.isHighHumidity(),
            world.getBlockLightValue(x, y + 2, z),
            blood,
            exposed,
            random);
        switch (change) {
            case GROW:
            case GROW_USE_FERTILIZER:
                if (world.setBlockMetadataWithNotify(x, y + 1, z, meta + 1, 2) && change == Change.GROW_USE_FERTILIZER
                    && soil(0, 0) >= 8) world.setBlockMetadataWithNotify(x, y, z, soil(0, 0) & 7, 2);
                break;
            case DIE:
                world.setBlock(x, y + 1, z, EarlyContent.DEAD_WHEAT, Math.min(6, meta & 7), 3);
                break;
            case DROP:
                Blocks.wheat.dropBlockAsItem(world, x, y + 1, z, meta, 0);
                world.setBlockToAir(x, y + 1, z);
                break;
            case BLIGHT:
                world.setBlockMetadataWithNotify(x, y + 1, z, meta | 8, 2);
                break;
            case INFECT_NEIGHBOR:
                int dx = random.nextInt(3) - 1, dy = random.nextInt(3) - 1, dz = random.nextInt(3) - 1;
                if ((dx != 0 || dy != 0 || dz != 0) && block(dx, dy + 1, dz) == Blocks.wheat) {
                    int neighbor = world.getBlockMetadata(x + dx, y + 1 + dy, z + dz);
                    if (neighbor < 8) world.setBlockMetadataWithNotify(x + dx, y + 1 + dy, z + dz, neighbor | 8, 2);
                }
                break;
            default:
                break;
        }
    }

    public static ArrayList<ItemStack> drops(int meta) {
        ArrayList<ItemStack> result = new ArrayList<>();
        WheatRules.Yield yield = WheatRules.harvest(meta);
        if (yield != WheatRules.Yield.NONE)
            result.add(new ItemStack(yield == WheatRules.Yield.WHEAT ? Items.wheat : Items.wheat_seeds));
        return result;
    }

    public static final class Dead extends BlockBush {

        public Dead() {
            setBlockTextureName("minecraft:deadbush");
            setBlockName("mitenewera.dead_wheat");
            setHardness(0);
            setCreativeTab(null);
        }

        @Override
        public boolean canBlockStay(World world, int x, int y, int z) {
            return world.getBlock(x, y - 1, z) == Blocks.farmland;
        }

        @Override
        public Item getItemDropped(int meta, Random random, int fortune) {
            return null;
        }
    }
}
