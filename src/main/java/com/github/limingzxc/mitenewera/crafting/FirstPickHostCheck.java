package com.github.limingzxc.mitenewera.crafting;

import static com.github.limingzxc.mitenewera.testing.SurvivalFixture.require;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ContainerPlayer;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.nbt.NBTTagCompound;

import com.github.limingzxc.mitenewera.content.EarlyContent;
import com.github.limingzxc.mitenewera.content.R196ContentItems;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.github.limingzxc.mitenewera.testing.SurvivalFixture;

import cpw.mods.fml.common.gameevent.TickEvent;

/** Runs the whole production path in ordinary survival mode on a fixed, supplied set of raw materials. */
public final class FirstPickHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "D06-01-first-pick";
    }

    @Override
    public void verify(HostTestContext context) {
        try (SurvivalFixture f = new SurvivalFixture(context)) {
            new Route(f).verify();
        }
    }

    static class Route {

        final SurvivalFixture f;
        final EntityPlayerMP p;
        final TimedCrafting.Ticks ticks = new TimedCrafting.Ticks();
        final Item chip = R196ContentItems.requireItem("flint_fragment");
        final Item nugget = R196ContentItems.copperNugget();
        final Item ingot = R196ContentItems.copperIngot();
        final Item bench = Item.getItemFromBlock(EarlyContent.BENCH);
        final Item log = Item.getItemFromBlock(Blocks.log);
        final Item plank = Item.getItemFromBlock(Blocks.planks);

        Route(SurvivalFixture f) {
            this.f = f;
            p = f.player;
        }

        void verify() {
            ContainerPlayer personal = (ContainerPlayer) p.inventoryContainer;
            grid(personal.craftMatrix, new ItemStack(Blocks.log));
            TimedCrafting view = TimedCrafting.of(personal);
            tick();
            require(
                view.message() == CraftingQuoteRules.Reason.STATION_REQUIRED.ordinal() && personal.getSlot(0)
                    .getStack() == null,
                "Log cannot become planks without a bench");
            personal.slotClick(0, 0, 0, p);
            tick();
            require(view.elapsed() == 0, "Invalid quote ran");
            grid(
                personal.craftMatrix,
                new ItemStack(Blocks.planks),
                new ItemStack(Blocks.planks),
                new ItemStack(Blocks.planks),
                new ItemStack(Blocks.planks));
            require(
                CraftingManager.getInstance()
                    .findMatchingRecipe(personal.craftMatrix, f.world) == null,
                "Instant table bypass");
            grid(personal.craftMatrix);
            f.clear();
            give(chip, 8);
            give(Items.leather, 2);
            give(Items.stick, 4);
            give(nugget, 36);
            makePick();
        }

        void makePick() {
            makeBench();
            makeMetalTools();
        }

        void makeBench() {
            craft(491, EarlyContent.SINEW, 4, Items.leather);
            craft(305, Items.flint, 1, chip, chip, chip, chip);
            craft(305, Items.flint, 1, chip, chip, chip, chip);
            craft(300, EarlyContent.HATCHET, 1, Items.flint, Items.stick, EarlyContent.SINEW, Items.stick);
            f.block(Blocks.log, 0);
            emptyHand();
            require(p.getHeldItem() == null, "Expected empty hotbar slot");
            require(!f.manager.tryHarvestBlock(f.x, f.y, f.z), "Hand removed log");
            select(EarlyContent.HATCHET);
            require(harvest() && f.spawned == 1 && f.drop.getItem() == log, "No real log drop");
            require(
                p.getHeldItem()
                    .getItemDamage() == 160,
                "Wrong hatchet wear");
            collectDrops();
            craft(312, bench, 1, Items.flint, EarlyContent.SINEW, Items.stick, log);
            placeBench(1, 0);
        }

        void makeMetalTools() {
            for (int i = 0; i < 4; i++)
                craft(54, ingot, 1, nugget, nugget, nugget, nugget, nugget, nugget, nugget, nugget, nugget);
            require(f.count(nugget) == 0 && f.count(ingot) == 4, "Nine-to-one conservation");
            if (f.count(Items.stick) < 2) {
                cutPlanks();
                craft(448, Items.stick, 4, plank, null, null, plank);
            }
            InventoryCrafting matrix = matrix();
            layOut(2, ingot, ingot, ingot, null, Items.stick, null, null, Items.stick);
            tick();
            require(
                TimedCrafting.of(p.openContainer)
                    .message() == CraftingQuoteRules.Reason.STATION_MATERIAL_LOW.ordinal(),
                "Flint bench allowed a copper pick");
            for (int i = 0; i < matrix.getSizeInventory(); i++) {
                if (matrix.getStackInSlot(i) != null) p.openContainer.slotClick(i + 1, 0, 1, p);
                require(matrix.getStackInSlot(i) == null, "Could not recover input");
            }
            require(f.count(ingot) == 4 && f.count(EarlyContent.PICK) == 0, "Wrong bench consumed metal");
            if (f.count(plank) < 3) cutPlanks();
            craft(319, bench, 1, ingot, Items.leather, null, Items.stick, plank);
            placeBench(2, 4);
            craft(448, Items.stick, 4, plank, null, null, plank);
            craft(2, EarlyContent.PICK, 1, ingot, ingot, ingot, null, Items.stick, null, null, Items.stick);
            require(f.count(ingot) == 0 && f.count(EarlyContent.PICK) == 1, "First copper pick count");
            closeBench();
            select(EarlyContent.PICK);
            ItemStack pick = p.getHeldItem();
            require(pick.getMaxDamage() == 4800 && pick.getItemDamage() == 0, "First pick quality");
            f.block(Blocks.coal_ore, 0);
            require(
                harvest() && f.spawned == 1 && f.drop.getItem() == Items.coal && pick.getItemDamage() == 120,
                "First coal and wear");
            collectDrops();
            f.block(EarlyContent.COPPER_ORE, 0);
            require(
                harvest() && f.spawned == 1
                    && f.drop.getItem() == Item.getItemFromBlock(EarlyContent.COPPER_ORE)
                    && pick.getItemDamage() == 370,
                "Copper ore and wear");
            collectDrops();
            select(Item.getItemFromBlock(EarlyContent.COPPER_ORE));
            ItemStack ore = p.getHeldItem();
            require(
                ore.tryPlaceItemIntoWorld(p, f.world, f.x, f.y - 1, f.z, 1, .5f, 1, .5f)
                    && f.world.getBlockMetadata(f.x, f.y, f.z) == 1,
                "Placed ore lost provenance");
            require(ore.stackSize == 0, "Placed ore not consumed");
            f.equip(null);
            select(EarlyContent.PICK);
            int selected = p.inventory.currentItem;
            NBTTagCompound saved = new NBTTagCompound();
            p.writeToNBT(saved);
            f.clear();
            p.readFromNBT(saved);
            p.inventory.currentItem = selected;
            require(
                p.getHeldItem() != null && p.getHeldItem()
                    .getItem() == EarlyContent.PICK
                    && p.getHeldItem()
                        .getItemDamage() == 370
                    && p.getHeldItem()
                        .getMaxDamage() == 4800,
                "Player save lost pick");
        }

        void cutPlanks() {
            closeBench();
            select(EarlyContent.HATCHET);
            f.block(Blocks.log, 0);
            require(harvest() && f.spawned == 1 && f.drop.getItem() == log, "Second log");
            collectDrops();
            openBench(1);
            craft(503, plank, 4, log);
        }

        boolean harvest() {
            return f.manager.tryHarvestBlock(f.x, f.y, f.z);
        }

        void collectDrops() {
            for (net.minecraft.entity.item.EntityItem entity : f.drops) {
                entity.delayBeforeCanPickup = 0;
                entity.onCollideWithPlayer(p);
                require(entity.isDead, "Pickup failed for " + entity.getEntityItem());
            }
            f.drops.clear();
        }

        void closeBench() {
            if (p.openContainer == p.inventoryContainer) return;
            for (int i = 0; i < matrix().getSizeInventory(); i++)
                require(matrix().getStackInSlot(i) == null, "Closing with inputs");
            p.openContainer.onContainerClosed(p);
            p.openContainer = p.inventoryContainer;
        }

        void emptyHand() {
            int free = p.inventory.getFirstEmptyStack();
            require(free >= 0, "No empty slot");
            p.inventory.mainInventory[free] = p.inventory.mainInventory[0];
            p.inventory.mainInventory[0] = null;
            p.inventory.currentItem = 0;
        }

        void select(Item item) {
            for (int i = 0; i < p.inventory.mainInventory.length; i++) {
                ItemStack stack = p.inventory.mainInventory[i];
                if (stack == null || stack.getItem() != item) continue;
                ItemStack first = p.inventory.mainInventory[0];
                p.inventory.mainInventory[0] = stack;
                p.inventory.mainInventory[i] = first;
                p.inventory.currentItem = 0;
                return;
            }
            throw new AssertionError("Not in inventory " + item);
        }

        void placeBench(int dx, int meta) {
            closeBench();
            select(bench);
            ItemStack stack = p.getHeldItem();
            require(
                stack.getItemDamage() == meta
                    && stack.tryPlaceItemIntoWorld(p, f.world, f.x + dx, f.y - 1, f.z, 1, .5f, 1, .5f)
                    && f.world.getBlockMetadata(f.x + dx, f.y, f.z) == meta,
                "Place bench " + meta);
            if (stack.stackSize == 0) f.equip(null);
            openBench(dx);
        }

        void openBench(int dx) {
            require(p.openContainer == p.inventoryContainer, "Another window is still open");
            p.openContainer = new ToolBench.Menu(p.inventory, f.world, f.x + dx, f.y, f.z);
            require(p.openContainer.canInteractWith(p), "Cannot interact with bench");
        }

        void give(Item item, int count) {
            require(p.inventory.addItemStackToInventory(new ItemStack(item, count)), "No room for raw material");
        }

        InventoryCrafting matrix() {
            return p.openContainer instanceof ContainerPlayer ? ((ContainerPlayer) p.openContainer).craftMatrix
                : ((ToolBench.Menu) p.openContainer).craftMatrix;
        }

        void tick() {
            f.next();
            TickEvent.PlayerTickEvent event = new TickEvent.PlayerTickEvent(TickEvent.Phase.END, p);
            ticks.onPlayerTick(event);
            ticks.onPlayerTick(event);
        }

        void layOut(int index, Item... inputs) {
            Container menu = p.openContainer;
            InventoryCrafting matrix = matrix();
            require(p.inventory.getItemStack() == null, "Cursor occupied");
            for (int i = 0; i < matrix.getSizeInventory(); i++)
                require(matrix.getStackInSlot(i) == null, "Unexpected prior ingredient");
            for (int i = 0; i < inputs.length; i++) {
                if (inputs[i] == null) continue;
                int slot = -1;
                for (int j = 0; j < 36; j++)
                    if (p.inventory.mainInventory[j] != null && p.inventory.mainInventory[j].getItem() == inputs[i]) {
                        slot = j;
                        break;
                    }
                require(slot >= 0, "Missing input for " + index + " slot " + i);
                int source = menu.getSlotFromInventory(p.inventory, slot).slotNumber;
                int before = f.count(inputs[i]);
                menu.slotClick(source, 0, 0, p);
                menu.slotClick(i + 1, 1, 0, p);
                if (p.inventory.getItemStack() != null) menu.slotClick(source, 0, 0, p);
                ItemStack placed = matrix.getStackInSlot(i);
                require(
                    placed != null && placed.getItem() == inputs[i]
                        && placed.stackSize == 1
                        && p.inventory.getItemStack() == null
                        && f.count(inputs[i]) == before - 1,
                    "Input count " + index + " slot " + i);
            }
        }

        void craft(int index, Item expected, int amount, Item... inputs) {
            Container menu = p.openContainer;
            InventoryCrafting matrix = matrix();
            layOut(index, inputs);
            int before = f.count(expected);
            require(
                menu.getSlot(0)
                    .getStack() == null,
                "Instant preview item " + index);
            TimedCrafting view = TimedCrafting.of(menu);
            menu.slotClick(0, 0, 0, p);
            require(
                view.recipe() == EarlyRecipes.INSTANCE.at(index) && view.period() >= 25,
                "Recipe unavailable " + index + " reason " + view.message());
            int period = view.period();
            for (int i = 0; i < period - 1; i++) tick();
            require(view.elapsed() == period - 1 && f.count(expected) == before, "Early award or double tick " + index);
            menu.slotClick(0, 0, 0, p);
            tick();
            tick();
            require(f.count(expected) == before + amount, "Award mismatch " + index);
            for (int i = 0; i < matrix.getSizeInventory(); i++)
                require(matrix.getStackInSlot(i) == null, "Unconsumed " + index);
        }
    }

    static void grid(InventoryCrafting matrix, ItemStack... items) {
        for (int i = 0; i < matrix.getSizeInventory(); i++)
            matrix.setInventorySlotContents(i, i < items.length ? items[i] : null);
    }
}
