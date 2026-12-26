package com.github.limingzxc.mitenewera.trial;

import net.minecraft.block.Block;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.inventory.Slot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.AxisAlignedBB;

import com.github.limingzxc.mitenewera.MiteNewEra;
import com.github.limingzxc.mitenewera.crafting.trial.TrialContainer;
import com.github.limingzxc.mitenewera.crafting.trial.TrialCraftingHostCheck;
import com.github.limingzxc.mitenewera.item.damage.CopperPickaxeItem;
import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.production.kiln.KilnContainer;
import com.github.limingzxc.mitenewera.production.kiln.KilnExtractionHostCheck;

import cpw.mods.fml.common.registry.GameRegistry;

/** New isolated camp only. Advance at server tick END. Crafting, eating, pickup delay and smelting use normal ticks. */
public final class CampPlaythrough {

    private enum Step {
        SUPPLIES,
        APPLE,
        SYNC,
        BREAD,
        ORE,
        LIGHT_KILN,
        FLINT,
        SINEW,
        KNIFE,
        FLINT_BENCH,
        PLACED_FLINT,
        PLANKS,
        STICKS,
        KILN,
        COLLECT_INGOTS,
        COPPER_BENCH,
        PLACED_COPPER,
        PICKAXE,
        DIG,
        FINAL_ORE,
        RECOVER,
        REDIG,
        RECOVERED_ORE,
        DONE
    }

    private Step step = Step.SUPPLIES;
    private int elapsed;
    private Item pending;
    private int expected;
    private long digStarted;

    public boolean advance(EntityPlayerMP player) {
        require(player.isEntityAlive() && !player.capabilities.isCreativeMode, "Need a living survival player");
        require(++elapsed <= 1000, "Timed out at " + step);
        if (pending != null) {
            require(player.openContainer instanceof TrialContainer, "Station closed during " + step);
            int found = count(player, pending);
            require(found <= expected, "Duplicate output at " + step);
            if (found < expected) return false;
            for (int slot = 1; slot <= 9; slot++) {
                require(
                    !player.openContainer.getSlot(slot)
                        .getHasStack(),
                    "Unconsumed grid input at " + step);
            }
            player.closeScreen();
            require(player.openContainer == player.inventoryContainer, "Station remained open at " + step);
            pending = null;
        }
        PlayerState food = PlayerStateModule.getOrCreate(player);
        Item ore = Item.getItemFromBlock(CopperOre.BLOCK);
        switch (step) {
            case SUPPLIES:
                require(
                    System.getProperty("mitenewera.campSmokeReport") != null && TrialCamp.FOLDER.startsWith("Smoke-")
                        && TrialCamp.FOLDER.equals(player.mcServer.getFolderName())
                        && player.mcServer.isSinglePlayer()
                        && player.worldObj.getSeed() == TrialCamp.SEED,
                    "Only an isolated smoke save may run the playthrough");
                require(food.getSatiation() == 1 && food.getNutrition() == 2, "Unexpected camp food");
                home(player);
                supplies(player);
                checkOakRecipe(player);
                KilnExtractionHostCheck.placeSaveProbe(player.getServerForPlayer());
                select(player, Items.apple);
                require(
                    player.theItemInWorldManager.tryUseItem(player, player.worldObj, player.getHeldItem())
                        && player.isUsingItem(),
                    "Apple use did not start");
                next(Step.APPLE);
                break;
            case APPLE:
                if (player.isUsingItem()) return false;
                require(
                    count(player, Items.apple) == 5 && food.getSatiation() == 3 && food.getNutrition() == 3,
                    "Expected a single S+2 N+1 apple intake");
                next(Step.SYNC);
                break;
            case SYNC:
                if (elapsed < 20) return false;
                require(food.getSatiation() == 3 && food.getNutrition() == 3, "Apple state changed before mining");
                select(player, Items.bread);
                require(
                    player.theItemInWorldManager.tryUseItem(player, player.worldObj, player.getHeldItem())
                        && player.isUsingItem(),
                    "Bread use did not start");
                next(Step.BREAD);
                break;
            case BREAD:
                if (player.isUsingItem()) return false;
                require(
                    count(player, Items.bread) == 5 && food.getSatiation() == 6 && food.getNutrition() == 5,
                    "Bread did not cap satiation or grant two nutrition");
                require(count(player, ore) == 0 && count(player, item("copper_ingot")) == 0, "Unexpected copper");
                quarry(player);
                for (int z = 1; z <= 5; z++) {
                    select(player, null);
                    for (int y = 6; y >= 4; y--) harvest(player, Blocks.gravel, -8, y, z);
                    if (z <= 4) {
                        select(player, Items.iron_pickaxe);
                        harvest(player, CopperOre.BLOCK, -9, 5, z);
                    }
                }
                next(Step.ORE);
                break;
            case ORE:
                if (!collect(player, ore, 4)) return false;
                home(player);
                select(player, ore);
                openKiln(player);
                next(Step.LIGHT_KILN);
                break;
            case LIGHT_KILN:
                if (player.openContainer instanceof KilnContainer) return false;
                require(count(player, ore) == 0, "Kiln did not consume all four inputs");
                require(count(player, Items.coal) == 3, "Kiln did not accept one coal");
                order(player, 0, "flint", 1, Step.FLINT);
                break;
            case FLINT:
                order(player, 0, "sinew", 4, Step.SINEW);
                break;
            case SINEW:
                order(player, 0, "flint_knife", 1, Step.KNIFE);
                break;
            case KNIFE:
                order(player, 0, "flint_bench", 1, Step.FLINT_BENCH);
                break;
            case FLINT_BENCH:
                place(player, -1, item("flint_bench"));
                next(Step.PLACED_FLINT);
                break;
            case PLACED_FLINT:
                // Allow the client to receive the new block before the OpenGui packet names its coordinates.
                if (elapsed < 5) return false;
                order(player, -1, "planks", 4, Step.PLANKS);
                break;
            case PLANKS:
                require(
                    count(player, item("flint_knife")) == 0 && count(player, Items.stick) == 0
                        && count(player, Item.getItemFromBlock(Blocks.planks)) == 4,
                    "Expected no starting sticks left after the knife and four new planks");
                order(player, 0, "stick", 4, Step.STICKS);
                break;
            case STICKS:
                require(
                    count(player, Items.stick) == 4 && count(player, Item.getItemFromBlock(Blocks.planks)) == 2,
                    "Two planks must produce exactly four sticks");
                next(Step.KILN);
                break;
            case KILN:
                NBTTagCompound kiln = new NBTTagCompound();
                player.worldObj.getTileEntity(2, 4, 0)
                    .writeToNBT(kiln);
                require(kiln.getInteger("Ingots") + kiln.getInteger("Ore") == 4, "Kiln material imbalance");
                if (kiln.getInteger("Ingots") != 4) return false;
                select(player, null);
                openKiln(player);
                next(Step.COLLECT_INGOTS);
                break;
            case COLLECT_INGOTS:
                if (player.openContainer instanceof KilnContainer) return false;
                require(
                    count(player, item("copper_ingot")) == 4 && player.inventory.getItemStack() == null,
                    "Missing four smelted ingots");
                MiteNewEra.LOG.info("Camp kiln: two right clicks and Shift delivered four ingots");
                order(player, -1, "copper_bench", 1, Step.COPPER_BENCH);
                break;
            case COPPER_BENCH:
                require(
                    count(player, item("copper_ingot")) == 3 && count(player, Items.stick) == 3
                        && count(player, Item.getItemFromBlock(Blocks.planks)) == 1,
                    "Wrong copper bench costs");
                place(player, 1, item("copper_bench"));
                next(Step.PLACED_COPPER);
                break;
            case PLACED_COPPER:
                if (elapsed < 5) return false;
                order(player, 1, "copper_pickaxe", 1, Step.PICKAXE);
                break;
            case PICKAXE:
                require(
                    count(player, item("copper_ingot")) == 0 && count(player, Items.stick) == 1
                        && count(player, Item.getItemFromBlock(Blocks.planks)) == 1,
                    "Expected three ingots and two sticks to make the copper pickaxe");
                quarry(player);
                select(player, item("copper_pickaxe"));
                require(
                    player.getHeldItem()
                        .getItem() instanceof CopperPickaxeItem
                        && player.getHeldItem()
                            .getItemDamage() == 0,
                    "Expected a fresh copper pickaxe");
                startDig(player, 0);
                next(Step.DIG);
                break;
            case DIG:
                if (!finishDig(player, 250)) return false;
                next(Step.FINAL_ORE);
                break;
            case FINAL_ORE:
                if (!collect(player, ore, 1)) return false;
                KilnExtractionHostCheck.verifySaveProbe(player.getServerForPlayer());
                select(player, ore);
                require(
                    player.theItemInWorldManager.activateBlockOrUseItem(
                        player,
                        player.worldObj,
                        player.getHeldItem(),
                        -9,
                        4,
                        5,
                        1,
                        .5F,
                        1F,
                        .5F) && player.worldObj.getBlock(-9, 5, 5) == CopperOre.BLOCK
                        && player.worldObj.getBlockMetadata(-9, 5, 5) == 1
                        && player.getHeldItem().stackSize == 0,
                    "Replaced ore lost its origin or was not consumed");
                player.inventory.setInventorySlotContents(player.inventory.currentItem, null);
                home(player);
                storePickaxe(player);
                checkReserve(player);
                next(Step.RECOVER);
                return true;
            case RECOVER:
                checkReserve(player);
                KilnExtractionHostCheck.verifySaveProbe(player.getServerForPlayer());
                MiteNewEra.LOG.info("Camp hopper retained exactly two ingots after reload");
                require(
                    player.worldObj.isAirBlock(-9, 5, 4) && player.worldObj.isAirBlock(-8, 5, 5)
                        && player.worldObj.getBlock(-1, 4, 0) == Block.getBlockFromItem(item("flint_bench"))
                        && player.worldObj.getBlock(1, 4, 0) == Block.getBlockFromItem(item("copper_bench")),
                    "Quarry or crafted stations were reset");
                home(player);
                select(player, null);
                click(player, -2, 4);
                require(player.openContainer instanceof ContainerChest, "Recovery chest did not open");
                player.openContainer.slotClick(26, player.inventory.currentItem, 2, player);
                require(
                    !player.openContainer.getSlot(26)
                        .getHasStack() && count(player, item("copper_pickaxe")) == 1
                        && player.getHeldItem()
                            .getItemDamage() == 250,
                    "Could not recover the same worn tool");
                player.closeScreen();
                quarry(player);
                startDig(player, 1);
                next(Step.REDIG);
                break;
            case REDIG:
                if (!finishDig(player, 500)) return false;
                next(Step.RECOVERED_ORE);
                break;
            case RECOVERED_ORE:
                if (!collect(player, ore, 1)) return false;
                home(player);
                storePickaxe(player);
                next(Step.DONE);
                return true;
            case DONE:
                return true;
            default:
                throw new AssertionError(step);
        }
        return false;
    }

    private void order(EntityPlayerMP player, int x, String result, int amount, Step target) {
        select(player, null);
        click(player, x, 4);
        require(player.openContainer instanceof TrialContainer, "Station failed to open at " + target);
        pending = TrialCraftingHostCheck.arrange(player, result, amount);
        expected = count(player, pending) + amount;
        // Every order waits for the client to receive and click the preview in this window.
        require(count(player, pending) < expected, "Instant crafting at " + target);
        player.openContainer.detectAndSendChanges();
        next(target);
    }

    private void startDig(EntityPlayerMP player, int meta) {
        require(
            player.worldObj.getBlock(-9, 5, 5) == CopperOre.BLOCK && player.worldObj.getBlockMetadata(-9, 5, 5) == meta
                && CopperOre.BLOCK.canHarvestBlock(player, meta),
            "Wrong ore origin or invalid tool");
        digStarted = player.worldObj.getTotalWorldTime();
        player.theItemInWorldManager.onBlockClicked(-9, 5, 5, 5);
    }

    private boolean finishDig(EntityPlayerMP player, int damage) {
        // EntityPlayerMP advances the manager once per real world tick. Allow for the post-death level penalty.
        long ticks = player.worldObj.getTotalWorldTime() - digStarted;
        require(
            player.worldObj.getBlock(-9, 5, 5) == CopperOre.BLOCK && player.getHeldItem()
                .getItemDamage() == damage - 250,
            "Premature break or wear");
        if (ticks < 190) return false;
        player.theItemInWorldManager.uncheckedTryHarvestBlock(-9, 5, 5);
        require(
            player.worldObj.isAirBlock(-9, 5, 5) && player.getHeldItem()
                .getItemDamage() == damage,
            "Expected a single harvest and 250 points of wear");
        MiteNewEra.LOG.info("Camp copper dig took {} world ticks, wear {}", ticks, damage);
        return true;
    }

    private void next(Step target) {
        MiteNewEra.LOG.info("Camp playthrough completed {} in {} ticks", step, elapsed);
        step = target;
        elapsed = 0;
    }

    private static void home(EntityPlayerMP player) {
        player.playerNetServerHandler.setPlayerLocation(0.5, 4, 2.5, 180, 15);
    }

    private static void quarry(EntityPlayerMP player) {
        player.playerNetServerHandler.setPlayerLocation(-6.5, 4, 3.5, 90, 0);
    }

    private static void checkOakRecipe(EntityPlayerMP player) {
        ItemStack logs = player.inventory.getStackInSlot(6)
            .copy();
        require(logs.getItem() == Item.getItemFromBlock(Blocks.log), "Missing camp oak supply");
        player.inventoryContainer.slotClick(1, 6, 2, player);
        require(
            !player.inventoryContainer.getSlot(0)
                .getHasStack() && ItemStack.areItemStacksEqual(
                    logs,
                    player.inventoryContainer.getSlot(1)
                        .getStack()),
            "Instant plank bypass in camp inventory");
        player.inventoryContainer.slotClick(1, 6, 2, player);
        require(ItemStack.areItemStacksEqual(logs, player.inventory.getStackInSlot(6)), "Oak stack not returned");
        MiteNewEra.LOG.info("Camp inventory rejected instant oak planks and returned the logs");
    }

    private static void supplies(EntityPlayerMP player) {
        click(player, -2, 4);
        require(player.openContainer instanceof ContainerChest, "Supply chest did not open");
        for (int i = 0; i < 8; i++) {
            ItemStack supply = player.openContainer.getSlot(i)
                .getStack();
            require(player.inventory.getStackInSlot(i) == null && supply != null, "Expected new camp supplies");
            ItemStack before = supply.copy();
            if (i == 5) {
                // Leave the other eleven sticks in the chest. Only the knife can use the starting stick.
                require(ItemStack.areItemStacksEqual(before, new ItemStack(Items.stick, 12)), "Wrong stick supply");
                int target = player.openContainer.getSlotFromInventory(player.inventory, i).slotNumber;
                player.openContainer.slotClick(i, 0, 0, player);
                player.openContainer.slotClick(target, 1, 0, player);
                player.openContainer.slotClick(i, 0, 0, player);
                require(
                    count(player, Items.stick) == 1 && player.inventory.getItemStack() == null,
                    "Expected exactly one starting stick");
                checkReserve(player);
                continue;
            }
            player.openContainer.slotClick(i, i, 2, player);
            require(
                ItemStack.areItemStacksEqual(before, player.inventory.getStackInSlot(i))
                    && !player.openContainer.getSlot(i)
                        .getHasStack(),
                "Hotbar transfer failed in slot " + i);
        }
        player.closeScreen();
    }

    private static void checkReserve(EntityPlayerMP player) {
        TileEntityChest chest = (TileEntityChest) player.worldObj.getTileEntity(-2, 4, 0);
        require(
            ItemStack.areItemStacksEqual(chest.getStackInSlot(5), new ItemStack(Items.stick, 11)),
            "Reserve sticks changed");
    }

    private static void storePickaxe(EntityPlayerMP player) {
        select(player, item("copper_pickaxe"));
        ItemStack used = player.getHeldItem()
            .copy();
        click(player, -2, 4);
        require(
            player.openContainer instanceof ContainerChest && !player.openContainer.getSlot(26)
                .getHasStack(),
            "Expected an empty last chest slot");
        player.openContainer.slotClick(26, player.inventory.currentItem, 2, player);
        player.closeScreen();
        TileEntityChest chest = (TileEntityChest) player.worldObj.getTileEntity(-2, 4, 0);
        require(
            count(player, item("copper_pickaxe")) == 0 && ItemStack.areItemStacksEqual(used, chest.getStackInSlot(26)),
            "Chest did not retain the worn pickaxe");
    }

    private static void harvest(EntityPlayerMP player, Block expected, int x, int y, int z) {
        require(
            player.worldObj.getBlock(x, y, z) == expected && expected.canHarvestBlock(player, 0)
                && expected.getPlayerRelativeBlockHardness(player, player.worldObj, x, y, z) > 0
                && player.theItemInWorldManager.tryHarvestBlock(x, y, z)
                && player.worldObj.isAirBlock(x, y, z),
            "Harvest failed at " + x + "," + y + "," + z);
    }

    private static boolean collect(EntityPlayerMP player, Item ore, int target) {
        AxisAlignedBB area = AxisAlignedBB.getBoundingBox(-11, 2, -2, -4, 9, 9);
        for (EntityItem drop : player.worldObj.getEntitiesWithinAABB(EntityItem.class, area)) {
            if (!drop.isDead && drop.getEntityItem()
                .getItem() == ore) drop.onCollideWithPlayer(player);
        }
        int amount = count(player, ore);
        require(amount <= target, "Duplicate copper drop");
        return amount == target;
    }

    private static void place(EntityPlayerMP player, int x, Item bench) {
        select(player, bench);
        require(player.worldObj.isAirBlock(x, 4, 0), "Occupied bench location");
        click(player, x, 3);
        require(
            player.worldObj.getBlock(x, 4, 0) == Block.getBlockFromItem(bench) && count(player, bench) == 0,
            "Could not place crafted bench");
    }

    private static void openKiln(EntityPlayerMP player) {
        require(
            player.theItemInWorldManager
                .activateBlockOrUseItem(player, player.worldObj, player.getHeldItem(), 2, 4, 0, 3, .5F, .5F, 1F)
                && player.openContainer instanceof KilnContainer,
            "Kiln did not open from the front");
    }

    private static void click(EntityPlayerMP player, int x, int y) {
        ItemStack held = player.getHeldItem();
        require(
            player.theItemInWorldManager
                .activateBlockOrUseItem(player, player.worldObj, held, x, y, 0, 1, .5F, 1F, .5F),
            "Block activation failed at " + x + "," + y);
        if (held != null && held == player.getHeldItem() && held.stackSize == 0) {
            player.inventory.setInventorySlotContents(player.inventory.currentItem, null);
        }
    }

    /** Move a real stack (or an empty slot) to the selected hotbar position using a native number-key swap. */
    private static void select(EntityPlayerMP player, Item item) {
        require(
            player.openContainer == player.inventoryContainer,
            "Unexpected menu " + player.openContainer.getClass());
        for (int i = 0; i < player.inventory.mainInventory.length; i++) {
            ItemStack stack = player.inventory.getStackInSlot(i);
            if (stack == null ? item != null : stack.getItem() != item) continue;
            if (i != player.inventory.currentItem) {
                Slot slot = player.inventoryContainer.getSlotFromInventory(player.inventory, i);
                player.inventoryContainer.slotClick(slot.slotNumber, player.inventory.currentItem, 2, player);
            }
            ItemStack selected = player.getHeldItem();
            require(selected == null ? item == null : selected.getItem() == item, "Failed hotbar swap");
            return;
        }
        throw new AssertionError("Missing inventory item " + item);
    }

    private static int count(EntityPlayerMP player, Item item) {
        int total = 0;
        for (ItemStack stack : player.inventory.mainInventory) {
            if (stack != null && stack.getItem() == item) total += stack.stackSize;
        }
        return total;
    }

    private static Item item(String name) {
        Item item = GameRegistry.findItem(MiteNewEra.MODID, name);
        require(item != null, "Missing trial item " + name);
        return item;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
