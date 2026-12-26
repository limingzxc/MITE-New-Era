package com.github.limingzxc.mitenewera.production.kiln;

import java.util.List;
import java.util.UUID;

import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityHopper;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;

import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

/** P13-P17. Exercise the actual slot, activation, persistence, extraction and block removal paths. */
public final class KilnBatchHostCheck implements HostRuleCheck {

    private static final int X = 9, Y = 232, Z = 9;

    @Override
    public String id() {
        return "D03-02-batch-kiln";
    }

    @Override
    public void verify(HostTestContext context) {
        WorldServer world = (WorldServer) context.getWorld();
        require(
            world.isAirBlock(X, Y, Z) && world.isAirBlock(X, Y, Z + 1)
                && world.isAirBlock(X, Y - 1, Z)
                && world.isAirBlock(X, Y - 2, Z)
                && drops(world).isEmpty()
                && orbs(world).isEmpty(),
            "Batch test needs an empty sky cell");
        FakePlayer player = new FakePlayer(world, new GameProfile(UUID.randomUUID(), "MNEBatch"));
        player.setPosition(X + .5, Y, Z + 2.5);
        String tileDrops = world.getGameRules()
            .getGameRuleStringValue("doTileDrops");
        try {
            world.getGameRules()
                .setOrCreateGameRule("doTileDrops", "true");
            require(world.setBlock(X, Y, Z, CopperKiln.block(), 3, 3), "Cannot place batch kiln");
            CopperKilnTile kiln = (CopperKilnTile) world.getTileEntity(X, Y, Z);
            checkFuelLimit(world, player, kiln);
            checkAdmission(world, player, kiln);
            checkOverheatedSave(kiln);
            kiln = checkHeat(world, player, kiln);
            kiln = checkBricks(world, player, kiln);
            checkPickup(world, player, kiln);
            checkRemoval(world, player, kiln);
        } finally {
            world.setBlockToAir(X, Y, Z);
            world.setBlockToAir(X, Y - 1, Z);
            for (EntityItem item : drops(world)) world.removeEntity(item);
            for (EntityXPOrb orb : orbs(world)) world.removeEntity(orb);
            world.getGameRules()
                .setOrCreateGameRule("doTileDrops", tileDrops);
        }
    }

    private static void checkFuelLimit(WorldServer world, FakePlayer player, CopperKilnTile kiln) {
        for (int meta : new int[] { 0, 1 }) {
            ItemStack full = new ItemStack(Items.coal, 16, meta);
            ItemStack extra = new ItemStack(Items.coal, 1, meta);
            ItemStack incoming = new ItemStack(Items.coal, 17, meta);
            KilnContainer window = open(world, player);
            player.inventory.setInventorySlotContents(0, incoming.copy());
            window.slotClick(1, 0, 2, player);
            expect(player.getHeldItem(), incoming);
            contents(kiln, null, null, null);
            window.slotClick(30, 0, 1, player);
            expect(player.getHeldItem(), extra);
            contents(kiln, null, full, null);
            window.slotClick(30, 0, 1, player);
            expect(player.getHeldItem(), extra);
            player.closeContainer();
            top(world, player, extra.copy(), extra);
            window = open(world, player);
            exchange(window, player, 1, null, full);
            exchange(window, player, 1, incoming.copy(), extra);
            exchange(window, player, 1, null, full);
            player.closeContainer();
        }
        NBTTagCompound legacy = new NBTTagCompound();
        kiln.writeToNBT(legacy);
        legacy.setInteger("Version", 1);
        legacy.removeTag("InputKind");
        legacy.removeTag("OutputKind");
        legacy.removeTag("FuelHeat");
        legacy.setInteger("Coal", 33);
        kiln.readFromNBT(legacy);
        top(world, player, new ItemStack(Items.coal), new ItemStack(Items.coal));
        KilnContainer window = open(world, player);
        window.slotClick(30, 0, 1, player);
        expect(player.getHeldItem(), new ItemStack(Items.coal));
        exchange(window, player, 1, null, new ItemStack(Items.coal, 33));
        player.closeContainer();
        player.inventory.setInventorySlotContents(0, null);
    }

    private static void checkAdmission(WorldServer world, FakePlayer player, CopperKilnTile kiln) {
        require(
            KilnStacks.fuel(charcoal(1)) == FurnaceFuel.CHARCOAL
                && KilnStacks.fuel(new ItemStack(Items.coal)) == FurnaceFuel.COAL,
            "Coal metadata selected the wrong fuel");
        for (ItemStack hot : new ItemStack[] { new ItemStack(Items.lava_bucket), new ItemStack(Items.blaze_rod) }) {
            require(KilnStacks.fuelDecision(hot) == FurnaceBody.FuelDecision.TOO_HOT, "Expected overheat");
            top(world, player, hot.copy(), hot);
            KilnContainer rejected = open(world, player);
            rejected.slotClick(1, 0, 2, player);
            expect(player.getHeldItem(), hot);
            rejected.slotClick(30, 0, 1, player);
            expect(player.getHeldItem(), hot);
            player.inventory.setInventorySlotContents(0, null);
            exchange(rejected, player, 1, hot.copy(), hot);
            player.closeContainer();
            contents(kiln, null, null, null);
        }
        ItemStack named = new ItemStack(Items.clay_ball);
        named.setStackDisplayName("Tagged clay");
        for (ItemStack invalid : new ItemStack[] { named, new ItemStack(Blocks.sand, 1, 1),
            new ItemStack(Blocks.sandstone, 1, 2), new ItemStack(Items.coal, 1, 2) }) {
            top(world, player, invalid.copy(), invalid);
            KilnContainer window = open(world, player);
            window.slotClick(30, 0, 1, player);
            expect(player.getHeldItem(), invalid);
            player.inventory.setInventorySlotContents(0, null);
            player.inventory.setItemStack(invalid.copy());
            for (int slot = 0; slot < 3; slot++) window.slotClick(slot, 0, 0, player);
            expect(player.inventory.getItemStack(), invalid);
            player.inventory.setItemStack(null);
            player.closeContainer();
            contents(kiln, null, null, null);
        }
        KilnContainer window = open(world, player);
        exchange(window, player, 0, new ItemStack(CopperKiln.block().ore), null);
        exchange(window, player, 1, charcoal(2), null);
        tick(kiln, 200);
        contents(kiln, new ItemStack(CopperKiln.block().ore), charcoal(2), null);
        exchange(window, player, 0, new ItemStack(Blocks.sand, 3), new ItemStack(CopperKiln.block().ore));
        player.closeContainer();
        top(world, player, new ItemStack(Items.clay_ball), new ItemStack(Items.clay_ball));
        top(world, player, new ItemStack(Items.coal), new ItemStack(Items.coal));
        tick(kiln, 200);
        contents(kiln, new ItemStack(Blocks.sand, 3), charcoal(2), null);
        require(kiln.cook() == 0 && kiln.burn() == 0, "Cold copper or short sand started a fire");
    }

    /** A refused candidate or active heat must leave the current inventory and progress intact. */
    private static void checkOverheatedSave(CopperKilnTile kiln) {
        NBTTagCompound before = new NBTTagCompound();
        kiln.writeToNBT(before);
        for (String field : new String[] { "FuelHeat", "Heat" }) {
            for (int heat : new int[] { 3, 4 }) {
                NBTTagCompound altered = (NBTTagCompound) before.copy();
                altered.setInteger("Coal", 1);
                altered.setInteger("Heat", 1);
                altered.setInteger("Duration", 1600);
                altered.setInteger("Burn", 1);
                altered.setInteger(field, heat);
                try {
                    kiln.readFromNBT(altered);
                    throw new AssertionError("Accepted excessive " + field);
                } catch (IllegalArgumentException expected) {
                    NBTTagCompound after = new NBTTagCompound();
                    kiln.writeToNBT(after);
                    require(before.equals(after), "Rejected heat changed the kiln");
                }
            }
        }
    }

    private static CopperKilnTile checkHeat(WorldServer world, FakePlayer player, CopperKilnTile kiln) {
        top(world, player, new ItemStack(Blocks.sand), null);
        tick(kiln, 199);
        require(kiln.burn() == 1402, "Incorrect charcoal duration");
        kiln = reload(world, kiln, false);
        contents(kiln, new ItemStack(Blocks.sand, 4), charcoal(1), null);
        tick(kiln, 1);
        contents(kiln, null, charcoal(1), new ItemStack(Blocks.sandstone));
        top(world, player, new ItemStack(Items.clay_ball), null);
        tick(kiln, 1);
        require(kiln.cook() == 0 && kiln.burn() == 1400, "Incompatible product advanced or stopped the fire");
        player.setSneaking(true);
        top(world, player, null, new ItemStack(Items.clay_ball));
        player.setSneaking(false);
        top(world, player, null, new ItemStack(Blocks.sandstone));
        top(world, player, player.getHeldItem(), null);
        KilnContainer window = open(world, player);
        exchange(window, player, 1, new ItemStack(Items.coal), charcoal(1));
        tick(kiln, 1399);
        require(kiln.burn() == 1 && kiln.cook() == 0, "Pending coal changed the active heat");
        contents(kiln, new ItemStack(Blocks.sandstone), new ItemStack(Items.coal), null);
        tick(kiln, 200);
        contents(kiln, null, null, new ItemStack(Blocks.glass));
        shiftInput(window, player, new ItemStack(Blocks.sand, 4));
        tick(kiln, 200);
        contents(kiln, null, null, new ItemStack(Blocks.glass, 2));
        exchange(window, player, 2, null, new ItemStack(Blocks.glass, 2));
        require(player.experienceTotal == 0 && orbs(world).isEmpty(), "Unexpected default heat-product XP");
        player.closeContainer();
        return kiln;
    }

    private static CopperKilnTile checkBricks(WorldServer world, FakePlayer player, CopperKilnTile kiln) {
        KilnContainer window = open(world, player);
        shiftInput(window, player, new ItemStack(Blocks.sand, 4));
        tick(kiln, 199);
        require(kiln.cook() == 199, "Missing sand progress");
        exchange(window, player, 0, new ItemStack(Items.clay_ball, 4), new ItemStack(Blocks.sand, 4));
        require(kiln.cook() == 0, "Equal-sized input swap reused sand progress");
        tick(kiln, 199);
        contents(kiln, new ItemStack(Items.clay_ball, 4), null, null);
        tick(kiln, 1);
        contents(kiln, null, null, new ItemStack(Items.brick, 4));
        shiftInput(window, player, new ItemStack(Items.clay_ball, 2));
        tick(kiln, 200);
        contents(kiln, null, null, new ItemStack(Items.brick, 6));
        shiftInput(window, player, new ItemStack(Items.clay_ball, 4));
        exchange(window, player, 1, charcoal(2), null);
        player.closeContainer();
        tick(kiln, 199);
        kiln = reload(world, kiln, true);
        contents(kiln, new ItemStack(Items.clay_ball, 4), charcoal(2), new ItemStack(Items.brick, 6));
        tick(kiln, 1);
        contents(kiln, new ItemStack(Items.clay_ball, 2), charcoal(2), new ItemStack(Items.brick, 8));
        int before = kiln.burn();
        tick(kiln, 1);
        require(kiln.cook() == 0 && kiln.burn() == before - 1, "Full output did not pause work");
        require(player.experienceTotal == 0 && orbs(world).isEmpty(), "Production awarded XP");
        return kiln;
    }

    private static CopperKilnTile reload(WorldServer world, CopperKilnTile old, boolean fixtureReward) {
        require(old.cook() == 199, "Save expected at cook 199");
        NBTTagCompound saved = new NBTTagCompound();
        old.writeToNBT(saved);
        CopperKilnTile restored;
        if (fixtureReward) {
            // Inject an explicit test value after loading. No reward is inferred from item identity.
            restored = new CopperKilnTile(3);
            restored.readFromNBT(saved);
        } else {
            restored = (CopperKilnTile) TileEntity.createAndLoadEntity(saved);
        }
        world.setTileEntity(X, Y, Z, restored);
        require(old.isInvalid() && restored.cook() == 199 && restored.burn() == old.burn(), "Lost saved progress");
        return restored;
    }

    private static void checkPickup(WorldServer world, FakePlayer player, CopperKilnTile kiln) {
        require(world.setBlock(X, Y - 1, Z, Blocks.hopper, 0, 3), "Cannot place batch hopper");
        TileEntityHopper hopper = (TileEntityHopper) world.getTileEntity(X, Y - 1, Z);
        for (int i = 0; i < 5; i++) hopper.setInventorySlotContents(i, new ItemStack(Items.stick));
        require(!hopper.func_145887_i() && orbs(world).isEmpty(), "Rejected pull transferred output or XP");
        contents(kiln, new ItemStack(Items.clay_ball, 2), charcoal(2), new ItemStack(Items.brick, 8));
        hopper.setInventorySlotContents(0, null);
        require(hopper.func_145887_i() && !hopper.func_145887_i(), "Missing transfer or ignored cooldown");
        expect(hopper.getStackInSlot(0), new ItemStack(Items.brick));
        for (int i = 0; i < 5; i++) hopper.setInventorySlotContents(i, null);
        contents(kiln, new ItemStack(Items.clay_ball, 2), charcoal(2), new ItemStack(Items.brick, 7));
        List<EntityXPOrb> rewards = orbs(world);
        require(
            rewards.size() == 1 && rewards.get(0)
                .getXpValue() == 3,
            "Expected one brick reward orb");
        KilnContainer window = open(world, player);
        window.slotClick(2, 1, 0, player);
        expect(player.inventory.getItemStack(), new ItemStack(Items.brick, 4));
        player.inventory.setItemStack(null);
        player.closeContainer();
        contents(kiln, new ItemStack(Items.clay_ball, 2), charcoal(2), new ItemStack(Items.brick, 3));
        require(
            PlayerStateModule.get(player)
                .getRawXp() == 12 && player.experienceTotal == 12,
            "Right-click must pay only for four bricks");
    }

    private static void checkRemoval(WorldServer world, FakePlayer player, CopperKilnTile kiln) {
        player.setSneaking(true);
        top(world, player, null, new ItemStack(Items.clay_ball, 2));
        ItemStack clay = player.getHeldItem();
        top(world, player, null, charcoal(2));
        ItemStack fuel = player.getHeldItem();
        player.setSneaking(false);
        contents(kiln, null, null, new ItemStack(Items.brick, 3));
        KilnContainer window = open(world, player);
        shiftInput(window, player, clay);
        shiftInput(window, player, fuel);
        player.closeContainer();
        require(world.setBlockToAir(X, Y, Z), "Cannot remove batch kiln");
        List<EntityItem> dropped = drops(world);
        require(
            dropped.size() == 3 && contains(dropped, new ItemStack(Items.clay_ball, 2))
                && contains(dropped, charcoal(2))
                && contains(dropped, new ItemStack(Items.brick, 3)),
            "Removal changed the residual stacks");
        require(player.experienceTotal == 12 && orbs(world).size() == 1, "Refund or removal awarded XP");
    }

    private static boolean contains(List<EntityItem> dropped, ItemStack expected) {
        for (EntityItem item : dropped) {
            if (ItemStack.areItemStacksEqual(item.getEntityItem(), expected)) return true;
        }
        return false;
    }

    private static void shiftInput(KilnContainer window, FakePlayer player, ItemStack stack) {
        player.inventory.setInventorySlotContents(0, stack);
        window.slotClick(30, 0, 1, player);
        require(player.getHeldItem() == null, "Shift refused a valid input");
    }

    private static void exchange(KilnContainer window, FakePlayer player, int slot, ItemStack put, ItemStack take) {
        player.inventory.setItemStack(put);
        window.slotClick(slot, 0, 0, player);
        expect(player.inventory.getItemStack(), take);
        player.inventory.setItemStack(null);
    }

    private static KilnContainer open(WorldServer world, FakePlayer player) {
        KilnContainer window = KilnContainer.open(player, world, X, Y, Z);
        player.openContainer = window;
        require(window != null && window.canInteractWith(player), "Cannot open batch kiln");
        return window;
    }

    private static void top(WorldServer world, FakePlayer player, ItemStack held, ItemStack result) {
        player.inventory.setInventorySlotContents(0, held);
        require(
            player.theItemInWorldManager.activateBlockOrUseItem(player, world, held, X, Y, Z, 1, .5F, 1F, .5F),
            "Top interaction was not handled");
        expect(player.getHeldItem(), result);
    }

    private static void tick(CopperKilnTile kiln, int ticks) {
        for (int i = 0; i < ticks; i++) kiln.updateEntity();
    }

    private static void contents(CopperKilnTile kiln, ItemStack input, ItemStack fuel, ItemStack output) {
        expect(
            kiln.slots()
                .getStackInSlot(0),
            input);
        expect(
            kiln.slots()
                .getStackInSlot(1),
            fuel);
        expect(
            kiln.slots()
                .getStackInSlot(2),
            output);
    }

    private static void expect(ItemStack actual, ItemStack expected) {
        require(ItemStack.areItemStacksEqual(actual, expected), "Expected " + expected + " but got " + actual);
    }

    private static ItemStack charcoal(int count) {
        return new ItemStack(Items.coal, count, 1);
    }

    private static List<EntityItem> drops(WorldServer world) {
        return world
            .getEntitiesWithinAABB(EntityItem.class, AxisAlignedBB.getBoundingBox(X, Y - 1, Z, X + 1, Y + 1, Z + 1));
    }

    private static List<EntityXPOrb> orbs(WorldServer world) {
        return world
            .getEntitiesWithinAABB(EntityXPOrb.class, AxisAlignedBB.getBoundingBox(X, Y, Z, X + 1, Y + 1, Z + 2));
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
