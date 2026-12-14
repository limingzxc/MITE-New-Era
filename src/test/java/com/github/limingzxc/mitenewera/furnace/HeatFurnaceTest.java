package com.github.limingzxc.mitenewera.furnace;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.EnumMap;
import java.util.Map;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;

import org.junit.BeforeClass;
import org.junit.Test;

import com.github.limingzxc.mitenewera.furnace.FurnaceCatalog.Body;
import com.github.limingzxc.mitenewera.furnace.FurnaceCatalog.Material;
import com.github.limingzxc.mitenewera.furnace.HeatFurnace.Mouth;

public class HeatFurnaceTest {

    static final FurnaceCatalog CATALOG = new FurnaceCatalog(bindings());

    @BeforeClass
    public static void bindNbtId() {
        TileEntity.addMapping(HeatFurnace.class, "D03TestOnly");
    }

    static Map<Material, ItemStack> bindings() {
        Map<Material, ItemStack> map = new EnumMap<>(Material.class);
        for (Material item : Material.values()) map.put(item, new ItemStack(new Item()));
        Item coal = new Item().setHasSubtypes(true);
        map.put(Material.COAL, new ItemStack(coal, 1, 0));
        map.put(Material.CHARCOAL, new ItemStack(coal, 1, 1));
        return map;
    }

    static HeatFurnace loaded(Body body, Material input, int count, Material fuel, int units) {
        HeatFurnace device = new HeatFurnace(CATALOG, body, ForgeDirection.EAST);
        assertTrue(device.insert(CATALOG.stack(input, count), false));
        assertTrue(device.insert(CATALOG.stack(fuel, units), true));
        return device;
    }

    static void run(HeatFurnace device, int ticks) {
        for (int i = 0; i < ticks; i++) device.tick(Mouth.OPEN);
    }

    static void check(ItemStack stack, Material item, int count) {
        assertEquals(item, CATALOG.identify(stack));
        assertEquals(count, stack.stackSize);
    }

    static NBTTagCompound save(HeatFurnace device) {
        NBTTagCompound tag = new NBTTagCompound();
        device.writeToNBT(tag);
        return tag;
    }

    @Test
    public void p13CharcoalCannotIgniteCopperAndCoalBurnsAcrossTwoProducts() {
        HeatFurnace f = loaded(Body.COBBLESTONE, Material.COPPER_ORE, 2, Material.CHARCOAL, 1);
        run(f, 200);
        assertNull(f.output());
        assertEquals(0, f.burnTicks());
        check(f.removeSupply(true), Material.CHARCOAL, 1);
        assertTrue(f.insert(CATALOG.stack(Material.COAL, 2), true));
        run(f, 199);
        assertNull(f.output());
        assertEquals(199, f.cookTicks());
        assertEquals(1402, f.burnTicks());
        run(f, 1);
        check(f.output(), Material.COPPER_INGOT, 1);
        run(f, 200);
        check(f.output(), Material.COPPER_INGOT, 2);
        check(f.fuel(), Material.COAL, 1);
        assertNull(f.input());
        assertEquals(1201, f.burnTicks());
    }

    @Test
    public void p13BodyLimitsAndLargeItemsAreCheckedAtInsertion() {
        int[] ceilings = { 1, 1, 1, 2, 3, 4 };
        Material[] fuels = { Material.CHARCOAL, Material.COAL, Material.LAVA_BUCKET, Material.BLAZE_ROD };
        for (Body body : Body.values()) {
            HeatFurnace f = new HeatFurnace(CATALOG, body, ForgeDirection.SOUTH);
            for (int i = 0; i < fuels.length; i++) {
                ItemStack stack = CATALOG.stack(fuels[i], 1);
                boolean allowed = i < ceilings[body.ordinal()];
                assertEquals(allowed, f.insert(stack, true));
                assertEquals(allowed ? 0 : 1, stack.stackSize);
                f.removeSupply(true);
            }
            assertEquals(body != Body.CLAY, f.insert(CATALOG.stack(Material.SAND, 4), false));
            assertEquals(body != Body.CLAY, f.insert(CATALOG.stack(Material.WOODEN_DOOR, 1), true));
        }
    }

    @Test
    public void p13RejectsBadBindingsAndUnsupportedStacksWithoutMutation() {
        Map<Material, ItemStack> map = bindings();
        map.put(Material.COAL, map.get(Material.CHARCOAL));
        assertThrows(IllegalArgumentException.class, () -> new FurnaceCatalog(map));
        map.remove(Material.COAL);
        map.remove(Material.BUCKET);
        map.remove(Material.GLASS);
        HeatFurnace f = new HeatFurnace(new FurnaceCatalog(map), Body.NETHERRACK, ForgeDirection.WEST);
        assertFalse(f.insert(map.get(Material.LAVA_BUCKET), true));
        assertFalse(f.insert(map.get(Material.SAND), false));
        assertFalse(f.insert(map.get(Material.BRICK), false));
        ItemStack tagged = map.get(Material.CHARCOAL);
        tagged.setTagCompound(new NBTTagCompound());
        assertFalse(f.insert(tagged, true));
        assertEquals(1, tagged.stackSize);
        assertNull(f.input());
        assertNull(f.fuel());
    }

    @Test
    public void p13LavaReturnsBucketAndHighHeatRecipesRequireTheirThreshold() {
        HeatFurnace f = loaded(Body.OBSIDIAN, Material.MITHRIL_ORE, 1, Material.LAVA_BUCKET, 1);
        run(f, 200);
        check(f.output(), Material.MITHRIL_INGOT, 1);
        check(f.fuel(), Material.BUCKET, 1);
        assertEquals(3200, f.fuelDuration());
        f.readFromNBT(save(f));
        check(f.removeSupply(true), Material.BUCKET, 1);
        f = loaded(Body.NETHERRACK, Material.ADAMANTIUM_ORE, 1, Material.LAVA_BUCKET, 1);
        run(f, 200);
        assertNull(f.output());
        check(f.removeSupply(true), Material.LAVA_BUCKET, 1);
        assertTrue(f.insert(CATALOG.stack(Material.BLAZE_ROD, 1), true));
        run(f, 200);
        check(f.output(), Material.ADAMANTIUM_INGOT, 1);
        assertEquals(2400, f.fuelDuration());
    }

    @Test
    public void p14SandRequiresFourAndBranchesOnActualHeat() {
        for (Material fuel : new Material[] { Material.CHARCOAL, Material.COAL }) {
            HeatFurnace f = loaded(Body.COBBLESTONE, Material.SAND, 3, fuel, 1);
            run(f, 200);
            assertNull(f.output());
            check(f.removeSupply(false), Material.SAND, 3);
            check(f.fuel(), fuel, 1);
            assertTrue(f.insert(CATALOG.stack(Material.SAND, 5), false));
            run(f, 200);
            check(f.output(), fuel == Material.COAL ? Material.GLASS : Material.SANDSTONE, 1);
            check(f.input(), Material.SAND, 1);
        }
        HeatFurnace f = loaded(Body.COBBLESTONE, Material.SANDSTONE, 1, Material.COAL, 1);
        run(f, 200);
        check(f.output(), Material.GLASS, 1);
    }

    @Test
    public void p14ExactlyFourSandFinishesAcrossTwoShortFuels() {
        HeatFurnace f = loaded(Body.SANDSTONE, Material.SAND, 4, Material.STICK, 2);
        run(f, 100);
        assertEquals(1, f.burnTicks());
        assertEquals(100, f.cookTicks());
        check(f.fuel(), Material.STICK, 1);
        run(f, 100);
        check(f.output(), Material.SANDSTONE, 1);
        assertNull(f.input());
        assertNull(f.fuel());
        assertEquals(1, f.burnTicks());
        run(f, 1);
        assertEquals(0, f.burnTicks());
    }

    @Test
    public void p14BricksRespectInputBatchAndRemainingCapacity() {
        for (int count = 1; count <= 5; count++) {
            for (int space = 0; space <= 5; space++) {
                HeatFurnace f = loaded(Body.CLAY, Material.CLAY_BALL, count, Material.CHARCOAL, 1);
                NBTTagCompound tag = save(f);
                tag.setTag("Output", CATALOG.encode(CATALOG.stack(Material.BRICK, 64 - space)));
                f.readFromNBT(tag);
                run(f, 200);
                int moved = Math.min(4, Math.min(space, count));
                check(f.output(), Material.BRICK, 64 - space + moved);
                if (count == moved) assertNull(f.input());
                else check(f.input(), Material.CLAY_BALL, count - moved);
                if (space == 0) check(f.fuel(), Material.CHARCOAL, 1);
            }
        }
    }

    private static HeatFurnace almostDone(int remaining, int fuel) {
        HeatFurnace f = loaded(Body.COBBLESTONE, Material.IRON_ORE, 1, Material.COAL, fuel);
        run(f, 199);
        NBTTagCompound tag = save(f);
        tag.setInteger("Burn", remaining);
        f.readFromNBT(tag);
        return f;
    }

    @Test
    public void p15TwoExtinguishesButOneCanReigniteAndFinishEvenWhenBlocked() {
        for (Mouth mouth : new Mouth[] { Mouth.BLOCKED, Mouth.FLOODED }) {
            HeatFurnace f = almostDone(2, 2);
            assertEquals(mouth == Mouth.FLOODED, f.tick(mouth));
            assertFalse(f.tick(mouth));
            assertEquals(0, f.burnTicks());
            assertEquals(0, f.cookTicks());
            check(f.fuel(), Material.COAL, 1);
            assertNull(f.output());
            f = almostDone(1, 2);
            assertFalse(f.tick(mouth));
            check(f.output(), Material.IRON_INGOT, 1);
            assertEquals(1600, f.burnTicks());
            assertNull(f.fuel());
        }
    }

    @Test
    public void p15OneWithoutReplacementExpiresBeforeCooking() {
        HeatFurnace f = almostDone(1, 1);
        assertFalse(f.tick(Mouth.FLOODED));
        assertNull(f.output());
        assertEquals(0, f.cookTicks());
        assertEquals(0, f.burnTicks());
        assertEquals(2, f.heatLevel());
        run(f, 1);
        assertEquals(0, f.heatLevel());
    }

    @Test
    public void p16MissingInputAndBlockedOutputLoseProgressWhileBurning() {
        for (Material obstacle : new Material[] { null, Material.IRON_INGOT, Material.BRICK }) {
            HeatFurnace f = almostDone(400, 1);
            NBTTagCompound tag = save(f);
            if (obstacle == null) f.removeSupply(false);
            else {
                tag.setTag("Output", CATALOG.encode(CATALOG.stack(obstacle, obstacle == Material.BRICK ? 1 : 8)));
                f.readFromNBT(tag);
            }
            run(f, 1);
            assertEquals(399, f.burnTicks());
            assertEquals(0, f.cookTicks());
            tag = save(f);
            tag.setTag("Output", new NBTTagCompound());
            tag.setTag("Input", CATALOG.encode(CATALOG.stack(Material.IRON_ORE, 1)));
            f.readFromNBT(tag);
            run(f, 199);
            assertNull(f.output());
            run(f, 1);
            check(f.output(), Material.IRON_INGOT, 1);
        }
    }

    @Test
    public void p16ThreeSlotsRoundTripAndResumeAtExactlyTheNextTick() {
        HeatFurnace f = loaded(Body.COBBLESTONE, Material.COPPER_ORE, 3, Material.COAL, 2);
        run(f, 399);
        HeatFurnace copy = new HeatFurnace(CATALOG, Body.COBBLESTONE, ForgeDirection.WEST);
        copy.readFromNBT(save(f));
        assertEquals(save(f), save(copy));
        assertEquals(ForgeDirection.EAST, copy.front());
        assertEquals(1202, copy.burnTicks());
        assertEquals(1600, copy.fuelDuration());
        assertEquals(2, copy.heatLevel());
        assertEquals(199, copy.cookTicks());
        copy.output().stackSize = 64;
        run(copy, 1);
        check(copy.output(), Material.COPPER_INGOT, 2);
        check(copy.input(), Material.COPPER_ORE, 1);
        check(copy.fuel(), Material.COAL, 1);
        run(f, 1);
        assertEquals(save(f), save(copy));
    }

    @Test
    public void p16MalformedNbtCannotPartiallyReplaceDevice() {
        HeatFurnace f = almostDone(50, 2);
        NBTTagCompound before = save(f);
        for (String key : new String[] { "Cook", "Burn", "Duration", "Heat", "Schema", "Output", "Body", "Fuel" }) {
            NBTTagCompound tag = save(f);
            tag.setInteger("x", 45);
            tag.setInteger(key, 9999);
            assertThrows(IllegalArgumentException.class, () -> f.readFromNBT(tag));
            assertEquals(before, save(f));
        }
        NBTTagCompound tag = save(f);
        tag.getCompoundTag("Fuel")
            .setInteger("Count", 17);
        assertThrows(IllegalArgumentException.class, () -> f.readFromNBT(tag));
        assertEquals(before, save(f));
    }
}
