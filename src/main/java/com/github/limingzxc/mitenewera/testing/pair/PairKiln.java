package com.github.limingzxc.mitenewera.testing.pair;

import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;

import com.github.limingzxc.mitenewera.content.R196ContentItems;
import com.github.limingzxc.mitenewera.production.kiln.CopperKiln;
import com.github.limingzxc.mitenewera.production.kiln.CopperKilnTile;
import com.github.limingzxc.mitenewera.production.kiln.KilnContainer;

/** E06-01, D03-02, D04-02. A contested copper batch followed by a live clay firing in the same kiln. */
public final class PairKiln {

    private static final int X = 8, Y = 64, Z = 8;

    private PairKiln() {}

    public static void setup(EntityPlayerMP a, EntityPlayerMP b) {
        World world = a.worldObj;
        if (world.isRemote || world != b.worldObj
            || a.dimension != 0
            || !"MNEA".equals(a.getCommandSenderName())
            || !"MNEB".equals(b.getCommandSenderName())
            || a.capabilities.isCreativeMode
            || b.capabilities.isCreativeMode
            || !inventory(a, false)
            || !inventory(b, false)) throw new AssertionError("Expected two fresh survival test players");
        for (int x = X - 3; x <= X + 3; x++) {
            for (int z = Z - 2; z <= Z + 4; z++) {
                for (int y = Y - 1; y <= Y + 2; y++) {
                    if (!world.isAirBlock(x, y, z)) throw new AssertionError("Occupied kiln test area");
                }
            }
        }
        for (int x = X - 3; x <= X + 3; x++) {
            for (int z = Z - 2; z <= Z + 4; z++) {
                if (!world.setBlock(x, Y - 1, z, Blocks.stone)) throw new AssertionError("Missing kiln platform");
            }
        }
        if (!world.setBlock(X, Y, Z, CopperKiln.block(), 3, 3)) throw new AssertionError("Could not place kiln");
        KilnContainer seed = KilnContainer.open(a, world, X, Y, Z);
        if (seed == null) throw new AssertionError("Cannot initialize kiln");
        seed.getSlot(2)
            .putStack(batch());
        if (!savedOutput(world, 4)) throw new AssertionError("Kiln output did not persist");
        a.playerNetServerHandler.setPlayerLocation(X - .5, Y, Z + 2.5, 207, 25);
        b.playerNetServerHandler.setPlayerLocation(X + 1.5, Y, Z + 2.5, 153, 25);
    }

    public static void open(EntityPlayerMP a, EntityPlayerMP b) {
        for (EntityPlayerMP player : new EntityPlayerMP[] { a, b }) {
            if (!player.theItemInWorldManager
                .activateBlockOrUseItem(player, player.worldObj, null, X, Y, Z, 3, .5F, .5F, 1F)
                || !view(player, true)) {
                throw new AssertionError("Missing shared kiln for " + player.getCommandSenderName());
            }
        }
    }

    public static String winner(EntityPlayerMP a, EntityPlayerMP b) {
        if (!view(a, false) || !view(b, false)) return null;
        if (settled(a, b, "A", false)) return "A";
        if (settled(a, b, "B", false)) return "B";
        return null;
    }

    static boolean settled(EntityPlayerMP a, EntityPlayerMP b, String winner, boolean fired) {
        if (!"A".equals(winner) && !"B".equals(winner)) return false;
        if (!inventory(a, "A".equals(winner)) || !inventory(b, "B".equals(winner), fired)) return false;
        World world = a.worldObj;
        if (world != b.worldObj || !emptyKiln(a)) return false;
        AxisAlignedBB area = AxisAlignedBB.getBoundingBox(X - 4, Y - 2, Z - 3, X + 5, Y + 4, Z + 6);
        for (EntityItem drop : world.getEntitiesWithinAABB(EntityItem.class, area)) {
            if (!drop.isDead) return false;
        }
        return true;
    }

    static boolean emptyKiln(EntityPlayerMP player) {
        KilnContainer kiln = KilnContainer.open(player, player.worldObj, X, Y, Z);
        return kiln != null && contents(kiln, null) && savedOutput(player.worldObj, 0);
    }

    static void supply(EntityPlayerMP b) {
        if (b.inventory.getStackInSlot(9) != null || b.inventory.getStackInSlot(10) != null)
            throw new AssertionError("Occupied clay supply slots");
        b.inventory.setInventorySlotContents(9, clay());
        b.inventory.setInventorySlotContents(10, charcoal());
    }

    static ItemStack clay() {
        return new ItemStack(Items.clay_ball, 4);
    }

    static ItemStack charcoal() {
        return new ItemStack(Items.coal, 1, 1);
    }

    static ItemStack bricks() {
        return new ItemStack(Items.brick, 4);
    }

    static boolean fired(EntityPlayerMP a, EntityPlayerMP b) {
        if (!view(a, bricks()) || !view(b, bricks())) return false;
        NBTTagCompound tag = new NBTTagCompound();
        a.worldObj.getTileEntity(X, Y, Z)
            .writeToNBT(tag);
        if (tag.getInteger("Heat") != 1 || tag.getInteger("Burn") != 1401
            || tag.getInteger("Duration") != 1600
            || tag.getInteger("Cook") != 0
            || tag.getInteger("Ingots") != 4) throw new AssertionError("Unexpected clay firing " + tag);
        return true;
    }

    private static boolean savedOutput(World world, int expected) {
        TileEntity tile = world.getTileEntity(X, Y, Z);
        if (!(tile instanceof CopperKilnTile) || tile.isInvalid()) return false;
        NBTTagCompound tag = new NBTTagCompound();
        tile.writeToNBT(tag);
        return tag.hasKey("Ingots", 3) && tag.getInteger("Ingots") == expected;
    }

    static ItemStack batch() {
        return new ItemStack(R196ContentItems.copperIngot(), 4);
    }

    static boolean view(EntityPlayer player, boolean full) {
        return view(player, full ? batch() : null);
    }

    static boolean view(EntityPlayer player, ItemStack output) {
        Container kiln = player.openContainer;
        if (!(kiln instanceof KilnContainer) || !kiln.canInteractWith(player)
            || !kiln.isPlayerNotUsingContainer(player)) return false;
        return contents(kiln, output);
    }

    private static boolean contents(Container kiln, ItemStack output) {
        for (int i = 0; i < 3; i++) {
            ItemStack stack = kiln.getSlot(i)
                .getStack();
            if (!ItemStack.areItemStacksEqual(stack, i == 2 ? output : null)) return false;
        }
        return true;
    }

    static boolean inventory(EntityPlayer player, boolean won) {
        return inventory(player, won, false);
    }

    static boolean inventory(EntityPlayer player, boolean won, boolean fired) {
        if (player.inventory.getItemStack() != null) return false;
        boolean found = false;
        boolean hasBricks = false;
        for (int i = 0; i < player.inventory.getSizeInventory(); i++) {
            ItemStack stack = player.inventory.getStackInSlot(i);
            if (stack == null) continue;
            if (i >= player.inventory.mainInventory.length) return false;
            if (!found && ItemStack.areItemStacksEqual(stack, batch())) found = true;
            else if (!hasBricks && ItemStack.areItemStacksEqual(stack, bricks())) hasBricks = true;
            else return false;
        }
        return found == won && hasBricks == fired;
    }
}
