package com.github.limingzxc.mitenewera.furnace;

import static com.github.limingzxc.mitenewera.testing.SurvivalFixture.require;

import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityFurnace;
import net.minecraft.tileentity.TileEntityHopper;

import com.github.limingzxc.mitenewera.content.EarlyContent;
import com.github.limingzxc.mitenewera.content.R196ContentItems;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.github.limingzxc.mitenewera.testing.SurvivalFixture;

public final class SurvivalFurnaceHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "D03-02-survival-furnaces";
    }

    @Override
    public void verify(HostTestContext context) {
        try (SurvivalFixture f = new SurvivalFixture(context)) {
            f.block(EarlyContent.CLAY_FURNACE, 2);
            SurvivalFurnace clay = (SurvivalFurnace) f.world.getTileEntity(f.x, f.y, f.z);
            require(
                clay instanceof SurvivalFurnace.Clay && !clay.isItemValidForSlot(1, new ItemStack(Items.coal))
                    && !clay.isItemValidForSlot(0, new ItemStack(EarlyContent.COPPER_ORE))
                    && clay.isItemValidForSlot(1, new ItemStack(Items.coal, 1, 1)),
                "Clay heat or size");
            FurnaceMenu menu = new FurnaceMenu(f.player.inventory, clay);
            f.player.openContainer = menu;
            f.equip(new ItemStack(Items.beef, 3));
            menu.slotClick(30, 0, 1, f.player);
            f.equip(new ItemStack(Items.stick, 6));
            menu.slotClick(30, 0, 1, f.player);
            require(clay.input() != null && clay.fuel() != null && f.player.getHeldItem() == null, "Shift supply");
            for (int i = 0; i < 199; i++) clay.updateEntity();
            require(clay.output() == null && clay.cookTicks() == 199, "Cook boundary");
            require(
                EarlyContent.CLAY_FURNACE.getLightValue(f.world, f.x, f.y, f.z) > 0
                    && f.world.getBlockMetadata(f.x, f.y, f.z) == 10,
                "Burning light and facing");
            NBTTagCompound tag = new NBTTagCompound();
            clay.writeToNBT(tag);
            TileEntity restored = TileEntity.createAndLoadEntity(tag);
            require(restored instanceof SurvivalFurnace.Clay, "Missing live clay registration");
            f.world.setTileEntity(f.x, f.y, f.z, restored);
            require(!menu.canInteractWith(f.player), "Old furnace remained open");
            clay = (SurvivalFurnace) restored;
            menu = new FurnaceMenu(f.player.inventory, clay);
            f.player.openContainer = menu;
            for (int i = 0; i < 401; i++) clay.updateEntity();
            require(
                clay.input() == null && clay.output() != null
                    && clay.output().stackSize == 3
                    && clay.output()
                        .getItem() == Items.cooked_beef,
                "Cook and reload");
            menu.slotClick(2, 1, 0, f.player);
            require(
                f.player.inventory.getItemStack().stackSize == 2 && clay.output().stackSize == 1
                    && f.state.getRawXp() == 8,
                "Right pickup or duplicate XP");
            menu.slotClick(2, 0, 0, f.player);
            menu.slotClick(2, 0, 0, f.player);
            require(
                f.player.inventory.getItemStack().stackSize == 3 && clay.output() == null && f.state.getRawXp() == 12,
                "Cursor top-up and replay");
            f.clear();
            require(
                clay.insert(new ItemStack(EarlyContent.DOUGH), false)
                    && clay.insert(new ItemStack(Items.stick, 2), true),
                "Dough supply");
            for (int i = 0; i < 200; i++) clay.updateEntity();
            menu.slotClick(2, 0, 1, f.player);
            require(f.count(Items.bread) == 1 && f.state.getRawXp() == 12, "Bread should give no XP");
            clay.updateEntity();
            require(
                EarlyContent.CLAY_FURNACE.getLightValue(f.world, f.x, f.y, f.z) == 0
                    && f.world.getBlockMetadata(f.x, f.y, f.z) == 2,
                "Spent oven should turn dark");
            require(
                clay.insert(new ItemStack(EarlyContent.LAMB), false)
                    && clay.insert(new ItemStack(Items.stick, 2), true),
                "Clay oven accepts raw lamb");
            for (int i = 0; i < 200; i++) clay.updateEntity();
            menu.slotClick(2, 0, 1, f.player);
            require(
                f.count(EarlyContent.COOKED_LAMB) == 1 && f.state.getRawXp() == 14,
                "Lamb should pay exactly two XP");
            f.clear();
            f.block(EarlyContent.STONE_FURNACE, 2);
            SurvivalFurnace stone = (SurvivalFurnace) f.world.getTileEntity(f.x, f.y, f.z);
            require(
                stone.insert(new ItemStack(EarlyContent.COPPER_ORE, 2), false)
                    && stone.insert(new ItemStack(Items.coal, 1, 1), true),
                "Copper inputs");
            stone.updateEntity();
            require(stone.burnTicks() == 0 && stone.fuel() != null, "Charcoal burned copper");
            stone.removeSupply(true);
            require(stone.insert(new ItemStack(Items.coal), true), "Coal fuel refused");
            for (int i = 0; i < 400; i++) stone.updateEntity();
            require(
                stone.output() != null && stone.output()
                    .getItem() == R196ContentItems.copperIngot() && stone.output().stackSize == 2,
                "Heat 2 copper batch");
            f.world.setBlock(f.x, f.y - 1, f.z, Blocks.hopper, 0, 2);
            TileEntityHopper hopper = (TileEntityHopper) f.world.getTileEntity(f.x, f.y - 1, f.z);
            for (int i = 0; i < hopper.getSizeInventory(); i++)
                hopper.setInventorySlotContents(i, new ItemStack(Blocks.dirt, 64));
            require(
                !TileEntityHopper.func_145891_a(hopper) && f.orbs == 0 && stone.output().stackSize == 2,
                "Full hopper rewarded");
            hopper.setInventorySlotContents(0, null);
            require(
                TileEntityHopper.func_145891_a(hopper) && f.orbs == 10
                    && hopper.getStackInSlot(0).stackSize == 1
                    && stone.output().stackSize == 1,
                "Hopper must pay per successful unit");
            menu = new FurnaceMenu(f.player.inventory, stone);
            f.player.openContainer = menu;
            menu.slotClick(2, 0, 1, f.player);
            require(
                stone.output() == null && f.count(R196ContentItems.copperIngot()) == 1
                    && f.state.getRawXp() == 24
                    && !TileEntityHopper.func_145891_a(hopper)
                    && f.orbs == 10,
                "Competing withdrawals duplicated");
            for (int i = 0; i < hopper.getSizeInventory(); i++) hopper.setInventorySlotContents(i, null);
            // Vanilla selects its own facing on placement.
            f.world.setBlock(f.x, f.y, f.z, Blocks.furnace, 0, 2);
            TileEntityFurnace nativeTile = (TileEntityFurnace) f.world.getTileEntity(f.x, f.y, f.z);
            nativeTile.setInventorySlotContents(0, new ItemStack(Blocks.iron_ore));
            nativeTile.setInventorySlotContents(1, new ItemStack(Items.coal, 1, 1));
            for (int i = 0; i < 201; i++) nativeTile.updateEntity();
            require(nativeTile.getStackInSlot(2) == null && nativeTile.getStackInSlot(1) != null, "Native heat bypass");
        }
    }
}
