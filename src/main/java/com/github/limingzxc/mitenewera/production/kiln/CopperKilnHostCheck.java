package com.github.limingzxc.mitenewera.production.kiln;

import java.util.List;
import java.util.UUID;

import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;

import com.github.limingzxc.mitenewera.content.R196ContentItems;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

/** D03-01. A disposable sky cell, a live TE and a server player with no network connection. */
public final class CopperKilnHostCheck implements HostRuleCheck {

    private static final int X = 12, Y = 247, Z = 12;

    @Override
    public String id() {
        return "D03-01-copper-kiln";
    }

    @Override
    public void verify(HostTestContext context) {
        WorldServer world = (WorldServer) context.getWorld();
        require(
            world.getBlock(X, Y, Z) == Blocks.air && world.getBlock(X, Y, Z + 1) == Blocks.air
                && drops(world).isEmpty(),
            "Kiln test area must be empty");
        require(
            FurnaceRecipes.smelting()
                .getSmeltingResult(new ItemStack(CopperKiln.block().ore)) == null,
            "Copper ore bypasses the kiln in a native furnace");
        FakePlayer player = new FakePlayer(world, new GameProfile(UUID.randomUUID(), "MNEKiln"));
        player.setPosition(X + .5, Y, Z + 2.5);
        String tileDrops = world.getGameRules()
            .getGameRuleStringValue("doTileDrops");
        try {
            world.getGameRules()
                .setOrCreateGameRule("doTileDrops", "true");
            require(world.setBlock(X, Y, Z, CopperKiln.block(), 3, 3), "Could not place kiln");
            require(!(world.getTileEntity(X, Y, Z) instanceof IInventory), "Unexpected automation access");
            checkInput(world, player);
            checkProduction(world, player);
            checkInterruption(world, player);
            checkWindow(world, player);
            checkBreak(world, player);
        } finally {
            world.setBlockToAir(X, Y, Z + 1);
            world.setBlockToAir(X, Y, Z);
            for (EntityItem entity : drops(world)) world.removeEntity(entity);
            world.getGameRules()
                .setOrCreateGameRule("doTileDrops", tileDrops);
        }
    }

    private static void checkInput(WorldServer world, FakePlayer player) {
        Item ore = CopperKiln.block().ore;
        ItemStack named = new ItemStack(ore);
        named.setStackDisplayName("Not a plain ore");
        for (ItemStack rejected : new ItemStack[] { new ItemStack(Items.coal, 1, 2), new ItemStack(Items.lava_bucket),
            new ItemStack(Items.blaze_rod), new ItemStack(Items.iron_ingot), named }) {
            hold(player, rejected);
            click(world, player);
            require(player.getHeldItem() == rejected && rejected.stackSize == 1, "Invalid input was consumed");
        }
        expect(world, 0, 0, 0, 0, 0);
        int limit = new ItemStack(ore).getMaxStackSize();
        insert(world, player, ore, limit);
        hold(player, new ItemStack(ore));
        click(world, player);
        require(player.getHeldItem() != null && player.getHeldItem().stackSize == 1, "Full slot took extra ore");
        expect(world, limit, 0, 0, 0, 0);
        hold(player, null);
        player.setSneaking(true);
        click(world, player);
        require(
            player.getHeldItem()
                .getItem() == ore && player.getHeldItem().stackSize == limit,
            "Ore refund mismatch");
        player.setSneaking(false);
    }

    private static void checkProduction(WorldServer world, FakePlayer player) {
        insert(world, player, CopperKiln.block().ore, 3);
        tick(world, 10);
        expect(world, 3, 0, 0, 0, 0);
        insert(world, player, Items.coal, 2);
        tick(world, 399);
        expect(world, 2, 1, 1, 1202, 199);
        require((world.getBlockMetadata(X, Y, Z) & 8) != 0, "Burning texture not selected");
        TileEntity original = world.getTileEntity(X, Y, Z);
        NBTTagCompound saved = new NBTTagCompound();
        original.writeToNBT(saved);
        require(saved.getInteger("Heat") == 2 && saved.getInteger("Duration") == 1600, "Heat or duration lost");
        checkSchema(saved);
        TileEntity loaded = TileEntity.createAndLoadEntity(saved);
        require(loaded instanceof CopperKilnTile, "Kiln mapping did not restore the tile");
        world.setTileEntity(X, Y, Z, loaded);
        require(original.isInvalid() && loaded == world.getTileEntity(X, Y, Z), "Kiln replacement failed");
        expect(world, 2, 1, 1, 1202, 199);
        tick(world, 1);
        expect(world, 1, 1, 2, 1201, 0);
        click(world, player);
        require(
            player.getHeldItem()
                .getItem() == R196ContentItems.copperIngot() && player.getHeldItem().stackSize == 2,
            "Wrong ingots on first pickup");
        hold(player, null);
        KilnContainer window = KilnContainer.open(player, world, X, Y, Z);
        player.openContainer = window;
        window.slotClick(2, 0, 0, player);
        require(player.inventory.getItemStack() == null, "Repeated pickup granted extra ingots");
        player.closeContainer();
        expect(world, 1, 1, 0, 1201, 0);
    }

    private static void checkSchema(NBTTagCompound saved) {
        require(saved.getInteger("Version") == 2, "Expected kiln schema 2");
        for (String key : new String[] { "InputKind", "OutputKind", "FuelHeat" }) {
            NBTTagCompound invalid = (NBTTagCompound) saved.copy();
            invalid.removeTag(key);
            reject(invalid);
        }
        NBTTagCompound legacy = (NBTTagCompound) saved.copy();
        legacy.setInteger("Version", 1);
        reject(legacy);
        legacy.removeTag("InputKind");
        legacy.removeTag("OutputKind");
        legacy.removeTag("FuelHeat");
        CopperKilnTile resumed = new CopperKilnTile();
        resumed.readFromNBT(legacy);
        NBTTagCompound upgraded = new NBTTagCompound();
        resumed.writeToNBT(upgraded);
        require(saved.equals(upgraded), "Original copper schema lost state on upgrade");
        legacy.setInteger("Heat", 1);
        reject(legacy);
    }

    private static void reject(NBTTagCompound invalid) {
        try {
            new CopperKilnTile().readFromNBT(invalid);
            throw new AssertionError("Accepted invalid kiln data " + invalid);
        } catch (IllegalArgumentException expected) {
            // Never invent a default item for an incomplete multi-product save.
        }
    }

    private static void checkInterruption(WorldServer world, FakePlayer player) {
        tick(world, 199);
        require(world.setBlock(X, Y, Z + 1, Blocks.stone), "Could not obstruct kiln");
        tick(world, 1);
        expect(world, 1, 1, 0, 0, 0);
        require(world.getBlockMetadata(X, Y, Z) == 3, "Front or unlit state lost");
        world.setBlockToAir(X, Y, Z + 1);
        tick(world, 1);
        expect(world, 1, 0, 0, 1600, 1);
        require(world.setBlock(X, Y, Z + 1, Blocks.water, 0, 2), "Could not flood kiln");
        tick(world, 1);
        expect(world, 1, 0, 0, 0, 0);
        world.setBlockToAir(X, Y, Z + 1);
        insert(world, player, Items.coal, 1);
        insert(world, player, CopperKiln.block().ore, 8);
        tick(world, 1601);
        expect(world, 1, 0, 8, 0, 0);
        insert(world, player, Items.coal, 1);
        tick(world, 3);
        expect(world, 1, 1, 8, 0, 0);
    }

    private static void checkWindow(WorldServer world, FakePlayer player) {
        KilnContainer view = KilnContainer.open(player, world, X, Y, Z);
        player.openContainer = view;
        require(
            view.canInteractWith(player) && view.getSlot(2)
                .getStack().stackSize == 8,
            "Wrong output");
        ItemStack named = new ItemStack(CopperKiln.block().ore);
        named.setStackDisplayName("Tagged ore");
        for (ItemStack invalid : new ItemStack[] { named, new ItemStack(Items.coal, 1, 2),
            new ItemStack(Blocks.dirt) }) {
            player.inventory.setItemStack(invalid);
            for (int slot = 0; slot < 3; slot++) view.slotClick(slot, 0, 0, player);
            require(player.inventory.getItemStack() == invalid && invalid.stackSize == 1, "Invalid window input");
        }
        player.inventory.setItemStack(null);
        view.slotClick(0, 0, 1, player);
        view.slotClick(1, 0, 1, player);
        expect(world, 0, 0, 8, 0, 0);
        for (int slot = 3; slot < 39; slot++) {
            if (view.getSlot(slot)
                .getHasStack()) view.slotClick(slot, 0, 1, player);
        }
        expect(world, 1, 1, 8, 0, 0);
        player.setPosition(X + 12, Y, Z);
        view.slotClick(2, 0, 0, player);
        require(!view.canInteractWith(player) && player.inventory.getItemStack() == null, "Remote pickup");
        player.setPosition(X + .5, Y, Z + 2.5);
        player.closeContainer();
        view.slotClick(2, 0, 0, player);
        expect(world, 1, 1, 8, 0, 0);
    }

    private static void checkBreak(WorldServer world, FakePlayer player) {
        player.setSneaking(true);
        click(world, player);
        require(
            player.getHeldItem()
                .getItem() == CopperKiln.block().ore,
            "Expected ore first");
        hold(player, null);
        click(world, player);
        require(
            player.getHeldItem()
                .getItem() == Items.coal,
            "Expected unburnt fuel");
        player.setSneaking(false);
        insert(world, player, Items.coal, 2);
        insert(world, player, CopperKiln.block().ore, 3);
        require(world.setBlockToAir(X, Y, Z), "Could not remove kiln");
        List<EntityItem> drops = drops(world);
        require(drops.size() == 3, "Expected three contents stacks");
        int ore = 0, coal = 0, ingots = 0;
        for (EntityItem entity : drops) {
            ItemStack stack = entity.getEntityItem();
            if (stack.getItem() == CopperKiln.block().ore) ore += stack.stackSize;
            if (stack.getItem() == Items.coal) coal += stack.stackSize;
            if (stack.getItem() == R196ContentItems.copperIngot()) ingots += stack.stackSize;
        }
        require(ore == 3 && coal == 2 && ingots == 8, "Missing or duplicated contents");
    }

    private static void hold(FakePlayer player, ItemStack stack) {
        player.inventory.setInventorySlotContents(player.inventory.currentItem, stack);
    }

    private static void insert(WorldServer world, FakePlayer player, Item item, int count) {
        hold(player, new ItemStack(item, count));
        for (int i = 0; i < count; i++) click(world, player);
        require(player.getHeldItem() == null, "Input not fully transferred");
    }

    private static void click(WorldServer world, FakePlayer player) {
        require(
            player.theItemInWorldManager
                .activateBlockOrUseItem(player, world, player.getHeldItem(), X, Y, Z, 1, .5F, 1F, .5F),
            "Activation was not handled");
    }

    private static void tick(WorldServer world, int count) {
        for (int i = 0; i < count; i++) world.getTileEntity(X, Y, Z)
            .updateEntity();
    }

    private static void expect(WorldServer world, int ore, int coal, int ingots, int burn, int cook) {
        NBTTagCompound tag = new NBTTagCompound();
        world.getTileEntity(X, Y, Z)
            .writeToNBT(tag);
        require(
            tag.getInteger("Ore") == ore && tag.getInteger("Coal") == coal
                && tag.getInteger("Ingots") == ingots
                && tag.getInteger("Burn") == burn
                && tag.getInteger("Cook") == cook,
            "Unexpected kiln state " + tag);
    }

    private static List<EntityItem> drops(WorldServer world) {
        return world
            .getEntitiesWithinAABB(EntityItem.class, AxisAlignedBB.getBoundingBox(X, Y, Z, X + 1, Y + 1, Z + 1));
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
