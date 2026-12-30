package com.github.limingzxc.mitenewera.furnace;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.Collections;

import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntityHopper;
import net.minecraftforge.common.util.ForgeDirection;

import org.junit.Test;

import com.github.limingzxc.mitenewera.furnace.FurnaceCatalog.Body;
import com.github.limingzxc.mitenewera.furnace.FurnaceCatalog.Material;
import com.github.limingzxc.mitenewera.furnace.FurnaceExtraction.Request;
import com.github.limingzxc.mitenewera.furnace.FurnaceExtraction.Result;
import com.github.limingzxc.mitenewera.player.PlayerState;

public class FurnaceExtractionTest {

    private static final FurnaceCatalog CATALOG = HeatFurnaceTest.CATALOG;
    private final PlayerState state = PlayerState.createNewPlayer();
    private final InventoryPlayer inventory = new InventoryPlayer(null);
    private final TileEntityHopper hopper = new TileEntityHopper();
    private final HeatFurnace source = HeatFurnaceTest.loaded(Body.CLAY, Material.CLAY_BALL, 8, Material.CHARCOAL, 1);
    private final FurnaceExtraction transfers = new FurnaceExtraction(Collections.singletonMap(Material.BRICK, 7));

    public FurnaceExtractionTest() {
        source.yCoord = 1;
        HeatFurnaceTest.run(source, 200);
    }

    private Request take(int count) {
        return transfers.player(source, inventory, 0, count, state, false, 6);
    }

    private static void rejected(Result result) {
        assertEquals(0, result.moved);
        assertEquals(0, result.experience);
        assertNull(result.orb);
    }

    @Test
    public void p17PartialPlayerReceiptChangesRawXpOnlyByActualCountOnce() {
        inventory.setInventorySlotContents(0, CATALOG.stack(Material.BRICK, 62));
        Request request = take(4);
        assertEquals(0, state.getRawXp());
        Result result = request.commit();
        assertEquals(2, result.moved);
        assertEquals(14, result.experience);
        assertNull(result.orb);
        rejected(request.commit());
        rejected(take(1).commit());
        assertEquals(14, state.getRawXp());
        HeatFurnaceTest.check(source.output(), Material.BRICK, 2);
        HeatFurnaceTest.check(inventory.getStackInSlot(0), Material.BRICK, 64);
        inventory.setInventorySlotContents(0, null);
        assertEquals(2, take(Integer.MAX_VALUE).commit().moved);
        assertNull(source.output());
        rejected(take(1).commit());
        assertEquals(28, state.getRawXp());
    }

    @Test
    public void p17PlayerRefusesInvalidSlotCountTagOrDifferentItem() {
        rejected(take(0).commit());
        rejected(take(-1).commit());
        rejected(
            transfers.player(source, inventory, 36, 1, state, false, 6)
                .commit());
        inventory.setInventorySlotContents(0, CATALOG.stack(Material.COAL, 1));
        rejected(take(1).commit());
        ItemStack tagged = CATALOG.stack(Material.BRICK, 1);
        tagged.setTagCompound(new NBTTagCompound());
        inventory.setInventorySlotContents(0, tagged);
        Request request = take(1);
        rejected(request.commit());
        inventory.setInventorySlotContents(0, null);
        rejected(request.commit());
        assertEquals(0, state.getRawXp());
        HeatFurnaceTest.check(source.output(), Material.BRICK, 4);
    }

    @Test
    public void p17UnknownIsNotZeroAndOverflowCannotConsumeItems() {
        FurnaceExtraction unknown = new FurnaceExtraction(Collections.singletonMap(Material.GLASS, 2));
        rejected(
            unknown.player(source, inventory, 0, 4, state, false, 6)
                .commit());
        rejected(
            unknown.hopper(source, hopper)
                .commit());
        assertThrows(
            IllegalArgumentException.class,
            () -> new FurnaceExtraction(Collections.singletonMap(Material.BRICK, -1)));
        FurnaceExtraction high = new FurnaceExtraction(Collections.singletonMap(Material.BRICK, Integer.MAX_VALUE));
        rejected(
            high.player(source, inventory, 0, 2, state, false, 6)
                .commit());
        state.changeExperience(1, false, 6);
        rejected(
            high.player(source, inventory, 0, 1, state, false, 6)
                .commit());
        assertEquals(1, state.getRawXp());
        assertNull(inventory.getStackInSlot(0));
        HeatFurnaceTest.check(source.output(), Material.BRICK, 4);
        FurnaceExtraction zero = new FurnaceExtraction(Collections.singletonMap(Material.BRICK, 0));
        Result result = zero.hopper(source, hopper)
            .commit();
        assertEquals(1, result.moved);
        assertNull(result.orb);
        assertEquals(0, result.experience);
    }

    @Test
    public void p17HopperTakesExactlyOneAndReleasesInFrontForEachFacing() {
        ForgeDirection[] faces = { ForgeDirection.NORTH, ForgeDirection.SOUTH, ForgeDirection.EAST,
            ForgeDirection.WEST };
        double[] x = { 3.5, 3.5, 4.5, 2.5 };
        double[] z = { -2.5, -.5, -1.5, -1.5 };
        for (int i = 0; i < faces.length; i++) {
            HeatFurnace f = new HeatFurnace(CATALOG, Body.CLAY, faces[i]);
            f.xCoord = hopper.xCoord = 3;
            f.yCoord = 10;
            hopper.yCoord = 9;
            f.zCoord = hopper.zCoord = -2;
            assertTrue(f.insert(CATALOG.stack(Material.CLAY_BALL, 4), false));
            assertTrue(f.insert(CATALOG.stack(Material.CHARCOAL, 1), true));
            HeatFurnaceTest.run(f, 200);
            Request pull = transfers.hopper(f, hopper);
            Result result = pull.commit();
            assertEquals(1, result.moved);
            assertEquals(7, result.orb.experience);
            assertEquals(x[i], result.orb.x, 0);
            assertEquals(10.5, result.orb.y, 0);
            assertEquals(z[i], result.orb.z, 0);
            assertEquals(.2, result.orb.velocityMultiplier, 0);
            rejected(pull.commit());
            HeatFurnaceTest.check(f.output(), Material.BRICK, 3);
            HeatFurnaceTest.check(hopper.getStackInSlot(0), Material.BRICK, i + 1);
        }
    }

    @Test
    public void p17HopperRechecksPositionAndSpaceAtCommit() {
        Request pull = transfers.hopper(source, hopper);
        hopper.xCoord = 1;
        rejected(pull.commit());
        hopper.xCoord = 0;
        hopper.yCoord = -1;
        rejected(
            transfers.hopper(source, hopper)
                .commit());
        hopper.yCoord = 0;
        for (int i = 0; i < hopper.getSizeInventory(); i++) {
            hopper.setInventorySlotContents(i, CATALOG.stack(Material.BRICK, 64));
        }
        rejected(
            transfers.hopper(source, hopper)
                .commit());
        hopper.setInventorySlotContents(1, CATALOG.stack(Material.COAL, 1));
        rejected(
            transfers.hopper(source, hopper)
                .commit());
        HeatFurnaceTest.check(source.output(), Material.BRICK, 4);
        hopper.setInventorySlotContents(3, CATALOG.stack(Material.BRICK, 63));
        assertEquals(
            7,
            transfers.hopper(source, hopper)
                .commit().experience);
        HeatFurnaceTest.check(hopper.getStackInSlot(3), Material.BRICK, 64);
        rejected(
            transfers.hopper(source, hopper)
                .commit());
        HeatFurnaceTest.check(source.output(), Material.BRICK, 3);
    }

    @Test
    public void p17PlayerAndHopperCannotBothCommitAgainstOneOutputSnapshot() {
        Request player = take(1);
        Request hopperFirst = transfers.hopper(source, hopper);
        assertEquals(1, hopperFirst.commit().moved);
        rejected(player.commit());
        assertEquals(0, state.getRawXp());
        Request hopperSecond = transfers.hopper(source, hopper);
        assertEquals(2, take(2).commit().moved);
        rejected(hopperSecond.commit());
        HeatFurnaceTest.check(source.output(), Material.BRICK, 1);
        HeatFurnaceTest.check(hopper.getStackInSlot(0), Material.BRICK, 1);
        HeatFurnaceTest.check(inventory.getStackInSlot(0), Material.BRICK, 2);
        assertEquals(14, state.getRawXp());
    }

    @Test
    public void p17SameCountAndMaterialInANewBatchInvalidateOldRequests() {
        Request old = take(1);
        assertEquals(4, take(4).commit().moved);
        HeatFurnaceTest.run(source, 200);
        HeatFurnaceTest.check(source.output(), Material.BRICK, 4);
        rejected(old.commit());
        assertEquals(28, state.getRawXp());
        assertEquals(1, take(1).commit().moved);
        assertEquals(35, state.getRawXp());
    }

    @Test
    public void p17OpeningSpaceAfterAFullOutputRequiresAnotherFullCook() {
        HeatFurnace f = HeatFurnaceTest.loaded(Body.COBBLESTONE, Material.COPPER_ORE, 9, Material.COAL, 2);
        HeatFurnaceTest.run(f, 1600);
        HeatFurnaceTest.check(f.output(), Material.COPPER_INGOT, 8);
        HeatFurnaceTest.run(f, 20);
        assertEquals(0, f.cookTicks());
        assertEquals(0, f.burnTicks());
        HeatFurnaceTest.check(f.fuel(), Material.COAL, 1);
        FurnaceExtraction rule = new FurnaceExtraction(Collections.singletonMap(Material.COPPER_INGOT, 3));
        assertEquals(
            1,
            rule.player(f, inventory, 0, 1, state, false, 6)
                .commit().moved);
        HeatFurnaceTest.run(f, 199);
        HeatFurnaceTest.check(f.output(), Material.COPPER_INGOT, 7);
        HeatFurnaceTest.check(f.input(), Material.COPPER_ORE, 1);
        HeatFurnaceTest.run(f, 1);
        HeatFurnaceTest.check(f.output(), Material.COPPER_INGOT, 8);
        assertNull(f.input());
        assertNull(f.fuel());
        assertEquals(3, state.getRawXp());
    }

    @Test
    public void p17IngotCapacityIsEnforcedEvenWhenFixtureItemAllowsMore() {
        HeatFurnace f = HeatFurnaceTest.loaded(Body.COBBLESTONE, Material.COPPER_ORE, 3, Material.COAL, 1);
        HeatFurnaceTest.run(f, 600);
        FurnaceExtraction rule = new FurnaceExtraction(Collections.singletonMap(Material.COPPER_INGOT, 3));
        inventory.setInventorySlotContents(0, CATALOG.stack(Material.COPPER_INGOT, 7));
        Result result = rule.player(f, inventory, 0, 3, state, false, 6)
            .commit();
        assertEquals(1, result.moved);
        assertEquals(3, state.getRawXp());
        HeatFurnaceTest.check(inventory.getStackInSlot(0), Material.COPPER_INGOT, 8);
        HeatFurnaceTest.check(f.output(), Material.COPPER_INGOT, 2);
    }
}
