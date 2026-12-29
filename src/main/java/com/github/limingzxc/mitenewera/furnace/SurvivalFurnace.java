package com.github.limingzxc.mitenewera.furnace;

import java.util.EnumMap;
import java.util.Map;

import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.ISidedInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.IHopper;
import net.minecraft.tileentity.TileEntityHopper;
import net.minecraftforge.common.util.ForgeDirection;

import com.github.limingzxc.mitenewera.content.EarlyContent;
import com.github.limingzxc.mitenewera.content.R196ContentItems;
import com.github.limingzxc.mitenewera.furnace.FurnaceCatalog.Body;
import com.github.limingzxc.mitenewera.furnace.FurnaceCatalog.Material;

/** Live IInventory view of the same stacks that are ticked and saved by HeatFurnace. */
public abstract class SurvivalFurnace extends HeatFurnace implements ISidedInventory {

    public static final class Clay extends SurvivalFurnace {

        public Clay() {
            super(Body.CLAY);
        }
    }

    public static final class Stone extends SurvivalFurnace {

        public Stone() {
            super(Body.COBBLESTONE);
        }
    }

    private static final class Bindings {

        static final FurnaceCatalog CATALOG = create();

        static FurnaceCatalog create() {
            Map<Material, ItemStack> m = new EnumMap<>(Material.class);
            m.put(Material.SAND, new ItemStack(Blocks.sand));
            m.put(Material.SANDSTONE, new ItemStack(Blocks.sandstone));
            m.put(Material.GLASS, new ItemStack(Blocks.glass));
            m.put(Material.CLAY_BALL, new ItemStack(Items.clay_ball));
            m.put(Material.BRICK, new ItemStack(Items.brick));
            m.put(Material.DOUGH, new ItemStack(EarlyContent.DOUGH));
            m.put(Material.BREAD, new ItemStack(Items.bread));
            m.put(Material.COPPER_ORE, new ItemStack(EarlyContent.COPPER_ORE));
            m.put(Material.COPPER_INGOT, new ItemStack(R196ContentItems.copperIngot()));
            m.put(Material.IRON_ORE, new ItemStack(Blocks.iron_ore));
            m.put(Material.IRON_INGOT, new ItemStack(Items.iron_ingot));
            m.put(Material.BEEF, new ItemStack(Items.beef));
            m.put(Material.STEAK, new ItemStack(Items.cooked_beef));
            m.put(Material.PORK, new ItemStack(Items.porkchop));
            m.put(Material.COOKED_PORK, new ItemStack(Items.cooked_porkchop));
            m.put(Material.CHICKEN, new ItemStack(Items.chicken));
            m.put(Material.COOKED_CHICKEN, new ItemStack(Items.cooked_chicken));
            m.put(Material.LAMB, new ItemStack(EarlyContent.LAMB));
            m.put(Material.COOKED_LAMB, new ItemStack(EarlyContent.COOKED_LAMB));
            m.put(Material.CHARCOAL, new ItemStack(Items.coal, 1, 1));
            m.put(Material.COAL, new ItemStack(Items.coal));
            m.put(Material.STICK, new ItemStack(Items.stick));
            m.put(Material.WOODEN_DOOR, new ItemStack(Items.wooden_door));
            String[] wood = { "OAK", "SPRUCE", "BIRCH", "JUNGLE" };
            for (int i = 0; i < wood.length; i++) {
                m.put(Material.valueOf("LOG_" + wood[i]), new ItemStack(Blocks.log, 1, i));
                m.put(Material.valueOf("PLANK_" + wood[i]), new ItemStack(Blocks.planks, 1, i));
            }
            return new FurnaceCatalog(m);
        }
    }

    private SurvivalFurnace(Body body) {
        super(Bindings.CATALOG, body, ForgeDirection.NORTH);
    }

    @Override
    public void updateEntity() {
        if (worldObj == null || worldObj.isRemote || isInvalid()) return;
        super.updateEntity();
        int meta = worldObj.getBlockMetadata(xCoord, yCoord, zCoord);
        int desired = (meta & 7) | (burnTicks() > 0 ? 8 : 0);
        if (meta != desired && worldObj.getTileEntity(xCoord, yCoord, zCoord) == this) {
            worldObj.setBlockMetadataWithNotify(xCoord, yCoord, zCoord, desired, 2);
            worldObj.func_147451_t(xCoord, yCoord, zCoord);
        }
    }

    @Override
    public int getSizeInventory() {
        return 3;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return slot == 0 ? input : slot == 1 ? fuel : slot == 2 ? output : null;
    }

    @Override
    public ItemStack decrStackSize(int index, int count) {
        ItemStack old = getStackInSlot(index);
        if (old == null || count <= 0) return null;
        ItemStack removed = old.splitStack(Math.min(old.stackSize, count));
        if (old.stackSize == 0) setInventorySlotContents(index, null);
        else markDirty();
        return removed;
    }

    @Override
    public ItemStack getStackInSlotOnClosing(int index) {
        return decrStackSize(index, Integer.MAX_VALUE);
    }

    @Override
    public void setInventorySlotContents(int index, ItemStack stack) {
        if (index == 0) input = stack;
        else if (index == 1) fuel = stack;
        else if (index == 2) output = stack;
        else throw new IllegalArgumentException("Unknown furnace slot");
        markDirty();
    }

    @Override
    public boolean isItemValidForSlot(int i, ItemStack stack) {
        Material item = catalog.identify(stack);
        return item != null
            && (i == 0 && catalog.recipe(body, item) != null || i == 1 && catalog.fuel(body, item) != null);
    }

    @Override
    public String getInventoryName() {
        return body == Body.CLAY ? "tile.mitenewera.clay_furnace.name" : "tile.mitenewera.stone_furnace.name";
    }

    @Override
    public boolean hasCustomInventoryName() {
        return false;
    }

    @Override
    public int getInventoryStackLimit() {
        return 64;
    }

    @Override
    public boolean isUseableByPlayer(EntityPlayer p) {
        return !isInvalid() && p.worldObj == worldObj
            && worldObj.getTileEntity(xCoord, yCoord, zCoord) == this
            && p.getDistanceSq(xCoord + .5, yCoord + .5, zCoord + .5) <= 64;
    }

    @Override
    public void openInventory() {}

    @Override
    public void closeInventory() {}

    @Override
    public int[] getAccessibleSlotsFromSide(int side) {
        return new int[] { side == 0 ? 2 : side == 1 ? 0 : 1 };
    }

    @Override
    public boolean canInsertItem(int index, ItemStack stack, int side) {
        return side != 0 && (side == 1 ? index == 0 : index == 1) && isItemValidForSlot(index, stack);
    }

    @Override
    public boolean canExtractItem(int index, ItemStack stack, int side) {
        return index == 2 && side == 0;
    }

    public static int reward(ItemStack stack) {
        if (stack == null) return 0;
        if (stack.getItem() == Items.cooked_beef) return 4;
        if (stack.getItem() == EarlyContent.COOKED_LAMB) return 2;
        if (stack.getItem() == Items.cooked_porkchop || stack.getItem() == Items.cooked_chicken) return 3;
        if (stack.getItem() == Items.iron_ingot || stack.getItem() == R196ContentItems.copperIngot()) return 10;
        return 0;
    }

    /** Invoke the normal hopper insertion before consuming or rewarding a single source unit. */
    public boolean pull(IHopper destination, int slot, int side) {
        if (worldObj == null || worldObj.isRemote
            || isInvalid()
            || output == null
            || !canExtractItem(slot, output, side)
            || destination.getWorldObj() != worldObj
            || worldObj.getTileEntity(xCoord, yCoord, zCoord) != this) return false;
        ItemStack one = output.copy();
        one.stackSize = 1;
        int xp = reward(one);
        ItemStack remaining = TileEntityHopper.func_145889_a(destination, one, -1);
        if (remaining != null && remaining.stackSize > 0) return false;
        withdraw(1);
        markDirty();
        if (xp > 0) {
            EntityXPOrb orb = new EntityXPOrb(worldObj, xCoord + .5, yCoord - .25, zCoord + .5, xp);
            orb.motionX *= .2;
            orb.motionY *= .2;
            orb.motionZ *= .2;
            worldObj.spawnEntityInWorld(orb);
        }
        return true;
    }
}
