package com.github.limingzxc.mitenewera.world.agriculture;

import static com.github.limingzxc.mitenewera.testing.SurvivalFixture.require;

import java.util.Random;

import net.minecraft.block.BlockCrops;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;

import com.github.limingzxc.mitenewera.content.EarlyContent;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.github.limingzxc.mitenewera.testing.SurvivalFixture;

public final class WheatHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "F02-02-wheat-cycle";
    }

    @Override
    public void verify(HostTestContext context) {
        try (SurvivalFixture f = new SurvivalFixture(context)) {
            int x = f.x, y = f.y, z = f.z;
            f.block(Blocks.grass, 0);
            ItemStack hoe = EarlyContent.HOE.crafted(2);
            f.equip(hoe);
            float before = f.state.getHunger();
            f.cancel = true;
            require(
                !hoe.tryPlaceItemIntoWorld(f.player, f.world, x, y, z, 1, .5f, 1, .5f)
                    && f.world.getBlock(x, y, z) == Blocks.grass
                    && hoe.getItemDamage() == 0
                    && f.state.getHunger() == before,
                "Cancelled tilling charged wear");
            f.cancel = false;
            require(
                hoe.tryPlaceItemIntoWorld(f.player, f.world, x, y, z, 1, .5f, 1, .5f)
                    && f.world.getBlock(x, y, z) == Blocks.farmland
                    && hoe.getItemDamage() == 50
                    && f.state.getHunger() == before + .25f,
                "Tilling cost");
            ItemStack seed = new ItemStack(Items.wheat_seeds, 2);
            f.equip(seed);
            require(
                seed.tryPlaceItemIntoWorld(f.player, f.world, x, y, z, 1, .5f, 1, .5f) && seed.stackSize == 1
                    && f.world.getBlock(x, y + 1, z) == Blocks.wheat
                    && !f.player.isUsingItem(),
                "Planting conflicted with eating");
            f.world.setBlock(x + 4, y + 1, z, Blocks.ice, 0, 2);
            f.world.setBlockMetadataWithNotify(x, y, z, 8, 2);
            ItemStack water = new ItemStack(EarlyContent.WATER_BOWL, 2);
            f.equip(water);
            MovingObjectPosition hit = new MovingObjectPosition(
                x,
                y,
                z,
                1,
                Vec3.createVectorHelper(x + .5, y + 1, z + .5));
            BowlWater.use(water, f.world, f.player, hit);
            BowlWater.use(water, f.world, f.player, hit);
            require(
                water.stackSize == 1 && f.count(Items.bowl) == 1 && f.world.getBlockMetadata(x, y, z) == 15,
                "Water or vessel duplicated");
            f.world.setBlockMetadataWithNotify(x, y, z, 9, 2);
            f.world.setBlock(x + 4, y + 1, z, Blocks.water, 0, 2);
            Blocks.farmland.updateTick(f.world, x, y, z, f.random);
            require(f.world.getBlockMetadata(x, y, z) == 15, "Automatic hydration");
            f.world.setBlockToAir(x + 4, y + 1, z);
            f.world.setBlockMetadataWithNotify(x, y + 1, z, 14, 2);
            BlockCrops wheat = (BlockCrops) Blocks.wheat;
            require(wheat.func_149851_a(f.world, x, y + 1, z, false), "Blight not curable");
            wheat.func_149853_b(f.world, f.random, x, y + 1, z);
            wheat.func_149853_b(f.world, f.random, x, y + 1, z);
            require(
                f.world.getBlockMetadata(x, y + 1, z) == 6 && !wheat.func_149851_a(f.world, x, y + 1, z, false),
                "Bone meal forced growth");
            int shadow = f.world.skylightSubtracted;
            Random force = new Random(25L) {

                @Override
                public int nextInt(int bound) {
                    return 0;
                }

                @Override
                public float nextFloat() {
                    return .99f;
                }
            };
            try {
                f.world.skylightSubtracted = 1;
                wheat.updateTick(f.world, x, y + 1, z, force);
                require(f.world.getBlockMetadata(x, y + 1, z) == 6, "Grew at light 14");
                f.world.skylightSubtracted = 0;
                wheat.updateTick(f.world, x, y + 1, z, force);
                require(
                    f.world.getBlockMetadata(x, y + 1, z) == 7 && f.world.getBlockMetadata(x, y, z) == 7,
                    "Growth or fertilizer consumption");
            } finally {
                f.world.skylightSubtracted = shadow;
            }
            for (int meta = 0; meta <= 15; meta++) {
                require(
                    wheat.getDrops(f.world, x, y + 1, z, meta, 3)
                        .size() == (meta == 0 || meta == 7 ? 1 : 0),
                    "Invalid wheat yield " + meta);
            }
            f.drop = null;
            f.spawned = 0;
            f.equip(null);
            require(
                f.manager.tryHarvestBlock(x, y + 1, z) && f.spawned == 1
                    && f.drop.getItem() == Items.wheat
                    && f.drop.stackSize == 1,
                "Wrong mature crop harvest");
            f.world.setBlock(x, y + 1, z, Blocks.wheat, 15, 2);
            wheat.updateTick(f.world, x, y + 1, z, force);
            require(
                f.world.getBlock(x, y + 1, z) == EarlyContent.DEAD_WHEAT && f.world.getBlockMetadata(x, y + 1, z) == 6,
                "Mature blight death");
            f.world.setBlockMetadataWithNotify(x, y, z, 8, 2);
            Blocks.farmland.onFallenUpon(f.world, x, y, z, f.player, 2);
            require(
                f.world.getBlock(x, y, z) == Blocks.farmland && f.world.isAirBlock(x, y + 1, z),
                "Trampled fertilized field");
        }
    }
}
