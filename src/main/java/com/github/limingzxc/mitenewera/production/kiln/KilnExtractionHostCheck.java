package com.github.limingzxc.mitenewera.production.kiln;

import java.util.List;
import java.util.UUID;

import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityHopper;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;

import com.github.limingzxc.mitenewera.content.R196ContentItems;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

/** D04-01. Two server-side viewers and a real hopper share a disposable east-facing kiln. */
public final class KilnExtractionHostCheck implements HostRuleCheck {

    private static final int X = 9, Y = 243, Z = 11;

    @Override
    public String id() {
        return "D04-01-kiln-extraction";
    }

    @Override
    public void verify(HostTestContext context) {
        WorldServer world = (WorldServer) context.getWorld();
        require(
            world.getBlock(X, Y, Z) == Blocks.air && world.getBlock(X + 1, Y, Z) == Blocks.air
                && world.getBlock(X, Y - 1, Z) == Blocks.air
                && world.getBlock(X, Y - 2, Z) == Blocks.air,
            "Extraction fixture needs an empty sky cell");
        List<EntityXPOrb> existing = orbs(world);
        try {
            require(world.setBlock(X, Y, Z, CopperKiln.block(), 5, 3), "Could not place kiln");
            require(world.setBlock(X, Y - 1, Z, Blocks.hopper, 0, 3), "Could not place hopper");
            TileEntityHopper hopper = (TileEntityHopper) world.getTileEntity(X, Y - 1, Z);
            checkDefault(world, hopper);
            // The positive reward belongs only to the isolated fixture, never the copper content definition.
            CopperKilnTile kiln = new CopperKilnTile(3);
            world.setTileEntity(X, Y, Z, kiln);
            checkViewers(world, kiln);
            require(freshOrbs(world, existing).isEmpty(), "Default or player extraction spawned an orb");
            checkAutomation(world, kiln, hopper, existing);
            checkOrdinaryInventory(world, hopper);
            require(freshOrbs(world, existing).size() == 2, "Unexpected additional rewards");
        } finally {
            removeFixture(world, Y);
            removeFixture(world, Y - 1);
            for (EntityXPOrb orb : freshOrbs(world, existing)) world.removeEntity(orb);
        }
    }

    private static void checkDefault(WorldServer world, TileEntityHopper hopper) {
        CopperKilnTile kiln = (CopperKilnTile) world.getTileEntity(X, Y, Z);
        kiln.slots()
            .setInventorySlotContents(0, new ItemStack(CopperKiln.block().ore, 2));
        kiln.slots()
            .setInventorySlotContents(1, new ItemStack(Items.coal));
        for (int i = 0; i < 400; i++) kiln.updateEntity();
        expectOutput(kiln, 2);
        FakePlayer player = player(world, "MNERealCopper");
        KilnContainer view = open(world, player);
        view.slotClick(2, 1, 0, player);
        ingots(player.inventory.getItemStack(), 1);
        xp(player, 0);
        require(hopper.func_145887_i(), "Failed to pull actual smelted copper");
        ingots(hopper.getStackInSlot(0), 1);
        expectOutput(kiln, 0);
        player.inventory.setItemStack(null);
        player.closeContainer();
        hopper.setInventorySlotContents(0, null);
        hopper.func_145896_c(0);
    }

    private static void checkViewers(WorldServer world, CopperKilnTile kiln) {
        FakePlayer first = player(world, "MNEKilnFirst");
        FakePlayer second = player(world, "MNEKilnSecond");
        KilnContainer a = open(world, first);
        KilnContainer b = open(world, second);
        kiln.slots()
            .setInventorySlotContents(0, new ItemStack(CopperKiln.block().ore));
        kiln.slots()
            .setInventorySlotContents(1, new ItemStack(Items.coal));
        for (int i = 0; i < 200; i++) kiln.updateEntity();
        expectOutput(kiln, 1);
        xp(first, 0);
        xp(second, 0);
        kiln.slots()
            .setInventorySlotContents(2, copper(7));
        ItemStack named = copper(2);
        named.setStackDisplayName("Different tag");
        first.inventory.setItemStack(named);
        a.slotClick(2, 0, 0, first);
        require(first.inventory.getItemStack() == named && named.stackSize == 2, "Mismatched cursor merged");
        first.inventory.setItemStack(copper(2));
        a.slotClick(-999, 0, 5, first);
        a.slotClick(2, 0, 0, first);
        expectOutput(kiln, 7);
        xp(first, 0);
        ingots(a.slotClick(2, 1, 0, first), 7);
        ingots(first.inventory.getItemStack(), 6);
        ingots(
            b.getSlot(2)
                .getStack(),
            3);
        xp(first, 12);
        second.inventory.setItemStack(copper(7));
        ingots(b.slotClick(2, 0, 0, second), 3);
        b.slotClick(2, 0, 0, second);
        ingots(second.inventory.getItemStack(), 8);
        expectOutput(kiln, 2);
        xp(second, 3);
        // A double-click on an empty player slot can also collect furnace output.
        a.slotClick(3, 0, 6, first);
        ingots(first.inventory.getItemStack(), 8);
        xp(first, 18);
        expectOutput(kiln, 0);
        second.inventory.setItemStack(null);
        b.slotClick(2, 0, 0, second);
        require(second.inventory.getItemStack() == null, "Second viewer duplicated output");
        xp(second, 3);

        first.inventory.setItemStack(null);
        for (int i = 0; i < first.inventory.mainInventory.length; i++) {
            first.inventory.setInventorySlotContents(i, new ItemStack(Items.stick, 64));
        }
        first.inventory.setInventorySlotContents(8, copper(7));
        kiln.slots()
            .setInventorySlotContents(2, copper(4));
        a.slotClick(2, 0, 1, first);
        ingots(first.inventory.getStackInSlot(8), 8);
        expectOutput(kiln, 3);
        xp(first, 21);
        require(a.slotClick(2, 0, 1, first) == null, "Full inventory accepted shift transfer");
        expectOutput(kiln, 3);
        xp(first, 21);
        second.closeContainer();
        require(
            second.theItemInWorldManager.activateBlockOrUseItem(second, world, null, X, Y, Z, 1, .5F, 1F, .5F),
            "Top pickup failed");
        ingots(second.getHeldItem(), 3);
        xp(second, 12);
        a.slotClick(2, 0, 0, first);
        require(first.inventory.getItemStack() == null, "Window duplicated top pickup");
        xp(first, 21);
        expectOutput(kiln, 0);
        first.closeContainer();
        KilnContainer numberKey = open(world, second);
        kiln.slots()
            .setInventorySlotContents(2, copper(2));
        numberKey.slotClick(2, 1, 2, second);
        ingots(second.inventory.getStackInSlot(1), 2);
        expectOutput(kiln, 0);
        xp(second, 18);
        second.closeContainer();
    }

    private static void checkAutomation(WorldServer world, CopperKilnTile kiln, TileEntityHopper hopper,
        List<EntityXPOrb> existing) {
        kiln.slots()
            .setInventorySlotContents(0, new ItemStack(CopperKiln.block().ore));
        kiln.slots()
            .setInventorySlotContents(1, new ItemStack(Items.coal));
        kiln.slots()
            .setInventorySlotContents(2, copper(3));
        FakePlayer player = player(world, "MNEHopperView");
        KilnContainer view = open(world, player);
        for (int count : new int[] { 64, 1 }) {
            for (int i = 0; i < 5; i++) hopper.setInventorySlotContents(i, new ItemStack(Items.stick, count));
            require(!hopper.func_145887_i() && !hopper.func_145888_j(), "Rejected pull triggered cooldown");
            for (int i = 0; i < 5; i++) {
                ItemStack stack = hopper.getStackInSlot(i);
                require(stack != null && stack.getItem() == Items.stick && stack.stackSize == count, "Hopper changed");
            }
            expectOutput(kiln, 3);
            require(freshOrbs(world, existing).isEmpty(), "Failed transfer spawned XP");
        }
        hopper.setInventorySlotContents(4, null);
        world.setBlockMetadataWithNotify(X, Y - 1, Z, 8, 4);
        require(!hopper.func_145887_i(), "Disabled hopper pulled an ingot");
        expectOutput(kiln, 3);
        require(freshOrbs(world, existing).isEmpty(), "Disabled hopper generated XP");
        world.setBlockMetadataWithNotify(X, Y - 1, Z, 0, 4);
        require(hopper.func_145887_i() && hopper.func_145888_j(), "First pull did not start cooldown");
        ingots(hopper.getStackInSlot(4), 1);
        ingots(
            view.getSlot(2)
                .getStack(),
            2);
        expectOutput(kiln, 2);
        checkOrbs(world, existing, 1);

        NBTTagCompound saved = save(kiln);
        CopperKilnTile resumed = new CopperKilnTile(3);
        resumed.readFromNBT(saved);
        world.setTileEntity(X, Y, Z, resumed);
        view.slotClick(2, 0, 0, player);
        require(player.inventory.getItemStack() == null, "Stale window extracted after tile replacement");
        xp(player, 0);
        player.closeContainer();
        for (int i = 0; i < 7; i++) hopper.updateEntity();
        expectOutput(resumed, 2);
        ingots(hopper.getStackInSlot(4), 1);
        checkOrbs(world, existing, 1);
        hopper.updateEntity();
        expectOutput(resumed, 1);
        ingots(hopper.getStackInSlot(4), 2);
        checkOrbs(world, existing, 2);

        // Loading a registered tile from NBT must not import the test-only reward.
        CopperKilnTile restored = (CopperKilnTile) TileEntity.createAndLoadEntity(save(resumed));
        world.setTileEntity(X, Y, Z, restored);
        for (int i = 0; i < 16; i++) hopper.updateEntity();
        require(!hopper.func_145887_i() && !hopper.func_145888_j(), "Empty pull succeeded");
        ingots(hopper.getStackInSlot(4), 3);
        expectOutput(restored, 0);
        NBTTagCompound tag = save(restored);
        require(tag.getInteger("Ore") == 1 && tag.getInteger("Coal") == 1, "Hopper removed inputs");
        checkOrbs(world, existing, 2);
        xp(player, 0);
    }

    private static void checkOrdinaryInventory(WorldServer world, TileEntityHopper hopper) {
        removeFixture(world, Y);
        require(world.setBlock(X, Y, Z, Blocks.dropper, 3, 3), "Could not place control inventory");
        IInventory other = (IInventory) world.getTileEntity(X, Y, Z);
        other.setInventorySlotContents(2, copper(2));
        require(hopper.func_145887_i(), "Native hopper transfer intercepted");
        ingots(other.getStackInSlot(2), 1);
        ingots(hopper.getStackInSlot(4), 4);
    }

    /** Independent of the player's supply count. Only invoked in a fresh automated camp world. */
    public static void placeSaveProbe(WorldServer world) {
        require(world.isAirBlock(3, 4, 5) && world.isAirBlock(3, 5, 5), "Expected empty hopper probe area");
        require(world.setBlock(3, 4, 5, Blocks.hopper, 0, 3), "Could not place save probe hopper");
        require(world.setBlock(3, 5, 5, CopperKiln.block(), 3, 3), "Could not place save probe kiln");
        CopperKilnTile kiln = (CopperKilnTile) world.getTileEntity(3, 5, 5);
        kiln.slots()
            .setInventorySlotContents(0, new ItemStack(CopperKiln.block().ore, 2));
        kiln.slots()
            .setInventorySlotContents(1, new ItemStack(Items.coal));
    }

    public static void verifySaveProbe(WorldServer world) {
        CopperKilnTile kiln = (CopperKilnTile) world.getTileEntity(3, 5, 5);
        TileEntityHopper hopper = (TileEntityHopper) world.getTileEntity(3, 4, 5);
        expectOutput(kiln, 0);
        require(save(kiln).getInteger("Ore") == 0 && save(kiln).getInteger("Coal") == 0, "Probe inputs retained");
        ingots(hopper.getStackInSlot(0), 2);
        for (int i = 1; i < 5; i++) require(hopper.getStackInSlot(i) == null, "Unexpected hopper contents");
    }

    private static FakePlayer player(WorldServer world, String name) {
        FakePlayer player = new FakePlayer(world, new GameProfile(UUID.randomUUID(), name));
        player.setPosition(X + 2.5, Y, Z + .5);
        return player;
    }

    private static KilnContainer open(WorldServer world, FakePlayer player) {
        KilnContainer view = KilnContainer.open(player, world, X, Y, Z);
        player.openContainer = view;
        require(view != null && view.canInteractWith(player), "Could not open kiln");
        return view;
    }

    private static void xp(FakePlayer player, int expected) {
        int actual = PlayerStateModule.get(player)
            .getRawXp();
        require(
            actual == expected && player.experienceTotal == expected,
            "Expected " + expected + " XP, got " + actual);
    }

    private static ItemStack copper(int count) {
        return new ItemStack(R196ContentItems.copperIngot(), count);
    }

    private static void ingots(ItemStack stack, int count) {
        require(
            ItemStack.areItemStacksEqual(stack, count == 0 ? null : copper(count)),
            "Expected " + count + " ingots");
    }

    private static NBTTagCompound save(CopperKilnTile kiln) {
        NBTTagCompound tag = new NBTTagCompound();
        kiln.writeToNBT(tag);
        return tag;
    }

    private static void expectOutput(CopperKilnTile kiln, int count) {
        ingots(
            kiln.slots()
                .getStackInSlot(2),
            count);
        require(save(kiln).getInteger("Ingots") == count, "Saved count differs from output slot");
    }

    private static List<EntityXPOrb> orbs(WorldServer world) {
        return world.getEntitiesWithinAABB(
            EntityXPOrb.class,
            AxisAlignedBB.getBoundingBox(X - 2, Y - 2, Z - 2, X + 4, Y + 3, Z + 3));
    }

    private static List<EntityXPOrb> freshOrbs(WorldServer world, List<EntityXPOrb> existing) {
        List<EntityXPOrb> spawned = orbs(world);
        spawned.removeAll(existing);
        return spawned;
    }

    private static void checkOrbs(WorldServer world, List<EntityXPOrb> existing, int count) {
        List<EntityXPOrb> spawned = freshOrbs(world, existing);
        require(spawned.size() == count, "Expected " + count + " orbs, got " + spawned.size());
        for (EntityXPOrb orb : spawned) {
            require(
                orb.getXpValue() == 3 && orb.posX == X + 1.5 && orb.posY == Y + .5 && orb.posZ == Z + .5,
                "Incorrect XP value or east-facing spawn position");
            require(
                Math.abs(orb.motionX) <= .040001 && Math.abs(orb.motionZ) <= .040001
                    && orb.motionY >= 0
                    && orb.motionY <= .080001,
                "XP velocity exceeds scaled Forge bounds");
        }
    }

    private static void removeFixture(WorldServer world, int y) {
        TileEntity tile = world.getTileEntity(X, y, Z);
        if (tile instanceof CopperKilnTile) {
            ((CopperKilnTile) tile).drain();
        } else if (tile instanceof TileEntityHopper || world.getBlock(X, y, Z) == Blocks.dropper) {
            IInventory inventory = (IInventory) tile;
            for (int i = 0; i < inventory.getSizeInventory(); i++) inventory.setInventorySlotContents(i, null);
        } else return;
        world.setBlockToAir(X, y, Z);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
