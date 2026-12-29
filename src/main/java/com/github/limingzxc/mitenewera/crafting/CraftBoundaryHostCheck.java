package com.github.limingzxc.mitenewera.crafting;

import static com.github.limingzxc.mitenewera.testing.SurvivalFixture.require;

import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.ContainerPlayer;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;

import com.github.limingzxc.mitenewera.content.EarlyContent;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.github.limingzxc.mitenewera.testing.SurvivalFixture;

public final class CraftBoundaryHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "D02-02-live-crafting";
    }

    @Override
    public void verify(HostTestContext context) {
        try (SurvivalFixture f = new SurvivalFixture(context)) {
            ContainerPlayer menu = (ContainerPlayer) f.player.inventoryContainer;
            InventoryCrafting grid = menu.craftMatrix;
            TimedCrafting view = TimedCrafting.of(menu);
            ItemStack leather = new ItemStack(Items.leather, 2);
            grid.setInventorySlotContents(1, leather);
            for (int mode : new int[] { 2, 3, 4, 6 }) menu.slotClick(0, 0, mode, f.player);
            pulse(f, view, 60);
            require(
                view.elapsed() == 0 && leather.stackSize == 2 && f.count(EarlyContent.SINEW) == 0,
                "Alternate click minted sinew");
            menu.slotClick(0, 0, 0, f.player);
            pulse(f, view, 10);
            require(view.elapsed() == 10 && view.period() == 50, "Did not progress");
            f.state.setFoodState(0, 0, 0, 0, 0, 0);
            pulse(f, view, 50);
            require(view.elapsed() == 10 && view.message() == TimedCrafting.PAUSED, "Missing energy pause");
            f.state.setFoodState(6, 6, 0, 0, 0, 0);
            pulse(f, view, 9);
            require(view.elapsed() == 19, "Did not resume");
            menu.slotClick(0, 1, 0, f.player);
            pulse(f, view, 50);
            require(view.elapsed() == 0 && leather.stackSize == 2, "Cancellation consumed input");
            menu.slotClick(0, 0, 0, f.player);
            pulse(f, view, 49);
            leather.setStackDisplayName("changed");
            pulse(f, view, 2);
            require(view.elapsed() == 0 && leather.stackSize == 2, "Tag replacement carried old work");
            menu.slotClick(0, 0, 0, f.player);
            pulse(f, view, 49);
            grid.setInventorySlotContents(1, null);
            grid.setInventorySlotContents(1, leather);
            pulse(f, view, 1);
            require(view.elapsed() == 0 && leather.stackSize == 2, "Reinserted ingredient kept old progress");
            for (int i = 0; i < 36; i++) f.player.inventory.setInventorySlotContents(i, new ItemStack(Blocks.dirt, 4));
            menu.slotClick(0, 0, 1, f.player);
            pulse(f, view, 55);
            require(view.message() == TimedCrafting.FULL && leather.stackSize == 2, "Full inventory lost ingredients");
            f.player.inventory.setInventorySlotContents(4, null);
            pulse(f, view, 1);
            require(f.count(EarlyContent.SINEW) == 4 && leather.stackSize == 1, "Retry was not atomic");
            pulse(f, view, 50);
            require(
                f.count(EarlyContent.SINEW) == 8 && grid.getStackInSlot(1) == null,
                "Shift did not cost a full second period");
            f.clear();
            FirstPickHostCheck
                .grid(grid, new ItemStack(Items.flint), new ItemStack(EarlyContent.SINEW), new ItemStack(Items.stick));
            menu.slotClick(0, 1, 0, f.player);
            require(view.message() == CraftingQuoteRules.Reason.EXPERIENCE_LOW.ordinal(), "Unpayable quality allowed");
            f.player.addExperience(60);
            menu.slotClick(0, 0, 0, f.player);
            require(view.grade() == 3 && view.price() == 60 && view.period() > 100, "Fine quote");
            pulse(f, view, view.period());
            require(
                f.count(EarlyContent.KNIFE) == 1 && f.player.inventory.getStackInSlot(0)
                    .getMaxDamage() == 600 && f.state.getRawXp() == 0 && f.client.getRawXp() == 0,
                "XP or grade did not commit exactly once");
            ItemStack damaged = EarlyContent.KNIFE.crafted(2);
            damaged.setItemDamage(1);
            FirstPickHostCheck.grid(grid, damaged, null, new ItemStack(Blocks.log));
            menu.slotClick(0, 0, 0, f.player);
            require(
                view.message() == CraftingQuoteRules.Reason.DAMAGED_INGREDIENT.ordinal(),
                "Damaged knife became bench");
            FirstPickHostCheck.grid(grid, new ItemStack(Items.leather));
            menu.slotClick(0, 0, 0, f.player);
            pulse(f, view, 49);
            menu.onContainerClosed(f.player);
            pulse(f, view, 2);
            require(view.recipe() == null && f.count(EarlyContent.SINEW) == 0, "Close committed an old session");
            f.clear();
            for (int i = 1; i < 36; i++) f.player.inventory.setInventorySlotContents(i, new ItemStack(Blocks.dirt, 4));
            FirstPickHostCheck
                .grid(grid, new ItemStack(EarlyContent.WATER_BOWL), null, null, new ItemStack(EarlyContent.FLOUR));
            menu.slotClick(0, 0, 0, f.player);
            pulse(f, view, 51);
            require(
                view.message() == TimedCrafting.FULL && f.count(EarlyContent.DOUGH) == 0
                    && grid.getStackInSlot(0) != null,
                "Dough made without space for vessel");
            f.player.inventory.setInventorySlotContents(1, null);
            pulse(f, view, 2);
            require(
                f.count(Items.bowl) == 1 && f.count(EarlyContent.DOUGH) == 1 && grid.getStackInSlot(3) == null,
                "Dough did not return exactly one empty bowl");
            f.clear();
            FirstPickHostCheck.grid(
                grid,
                new ItemStack(EarlyContent.WATER_BOWL),
                new ItemStack(Blocks.red_mushroom),
                new ItemStack(Blocks.brown_mushroom));
            menu.slotClick(0, 0, 0, f.player);
            pulse(f, view, 30);
            require(f.count(Items.bowl) == 0 && f.count(Items.mushroom_stew) == 1, "Stew duplicated vessel");
        }
    }

    private static void pulse(SurvivalFixture f, TimedCrafting view, int count) {
        for (int i = 0; i < count; i++) {
            f.next();
            view.tick(f.player);
        }
    }
}
