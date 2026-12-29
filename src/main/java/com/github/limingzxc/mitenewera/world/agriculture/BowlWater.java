package com.github.limingzxc.mitenewera.world.agriculture;

import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import com.github.limingzxc.mitenewera.content.EarlyContent;

/** Exchange exactly one vessel. A full inventory leaves the remainder as a world drop. */
public final class BowlWater {

    private BowlWater() {}

    public static ItemStack use(ItemStack stack, World world, EntityPlayer player, MovingObjectPosition hit) {
        if (world.isRemote || stack == null
            || stack != player.getHeldItem()
            || stack.stackSize <= 0
            || stack.stackSize > stack.getMaxStackSize()
            || hit == null
            || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK
            || !player.isEntityAlive()
            || world != player.worldObj) return stack;
        int x = hit.blockX, y = hit.blockY, z = hit.blockZ;
        if (!world.blockExists(x, y, z) || !world.canMineBlock(player, x, y, z)
            || !player.canPlayerEdit(x, y, z, hit.sideHit, stack)) return stack;
        Item result;
        if (stack.getItem() == Items.bowl) {
            ForgeDirection face = ForgeDirection.getOrientation(hit.sideHit);
            if (world.getBlock(x, y, z)
                .getMaterial() != Material.water
                && world.getBlock(x + face.offsetX, y + face.offsetY, z + face.offsetZ)
                    .getMaterial() != Material.water)
                return stack;
            result = EarlyContent.WATER_BOWL;
        } else if (stack.getItem() == EarlyContent.WATER_BOWL) {
            if (world.getBlock(x, y, z) == Blocks.wheat) y--;
            if (hit.sideHit != 1 || world.getBlock(x, y, z) != Blocks.farmland
                || !player.canPlayerEdit(x, y, z, 1, stack)) return stack;
            if (world.provider.isHellWorld) world.playSoundEffect(x + .5, y + 1, z + .5, "random.fizz", .5f, 2f);
            else if (!world.setBlockMetadataWithNotify(x, y, z, world.getBlockMetadata(x, y, z) | 7, 2)) return stack;
            if (player.capabilities.isCreativeMode) return stack;
            result = Items.bowl;
        } else return stack;
        ItemStack replacement = new ItemStack(result);
        if (stack.stackSize == 1) return replacement;
        stack.stackSize--;
        if (!player.inventory.addItemStackToInventory(replacement))
            player.dropPlayerItemWithRandomChoice(replacement, false);
        return stack;
    }
}
