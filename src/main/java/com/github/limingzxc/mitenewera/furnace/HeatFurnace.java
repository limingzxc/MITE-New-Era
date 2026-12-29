package com.github.limingzxc.mitenewera.furnace;

import java.util.Objects;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;

import com.github.limingzxc.mitenewera.furnace.FurnaceCatalog.Body;
import com.github.limingzxc.mitenewera.furnace.FurnaceCatalog.Fuel;
import com.github.limingzxc.mitenewera.furnace.FurnaceCatalog.Material;
import com.github.limingzxc.mitenewera.furnace.FurnaceCatalog.Recipe;

/** D03-01 server-owned device. The registered subclass supplies a body and verified bindings. */
public class HeatFurnace extends TileEntity {

    public enum Mouth {
        OPEN,
        FLOODED,
        BLOCKED
    }

    final FurnaceCatalog catalog;
    final Body body;
    private ForgeDirection front;
    ItemStack input;
    ItemStack fuel;
    ItemStack output;
    private int heat;
    private int duration;
    private int burn;
    private int cook;

    public HeatFurnace(FurnaceCatalog catalog, Body body, ForgeDirection front) {
        this.catalog = Objects.requireNonNull(catalog);
        this.body = Objects.requireNonNull(body);
        this.front = horizontal(front);
    }

    private static ForgeDirection horizontal(ForgeDirection direction) {
        if (direction == ForgeDirection.UNKNOWN || direction.offsetY != 0) {
            throw new IllegalArgumentException("Expected a horizontal furnace front");
        }
        return direction;
    }

    public ForgeDirection front() {
        return front;
    }

    final void orient(ForgeDirection facing) {
        front = horizontal(facing);
        markDirty();
    }

    public int burnTicks() {
        return burn;
    }

    public int cookTicks() {
        return cook;
    }

    public int heatLevel() {
        return heat;
    }

    public int fuelDuration() {
        return duration;
    }

    public ItemStack input() {
        return ItemStack.copyItemStack(input);
    }

    public ItemStack fuel() {
        return ItemStack.copyItemStack(fuel);
    }

    public ItemStack output() {
        return ItemStack.copyItemStack(output);
    }

    // Production, load and every successful withdrawal replace the stack. An old request
    // cannot address a new batch, even if the same material and count reappear.
    Object outputIdentity() {
        return output;
    }

    Material product() {
        return catalog.identify(output);
    }

    int productLimit() {
        return catalog.limit(product());
    }

    void withdraw(int count) {
        if (output == null || count <= 0 || count > output.stackSize) {
            throw new IllegalArgumentException("Invalid withdrawal");
        }
        int remaining = output.stackSize - count;
        output = remaining == 0 ? null : catalog.stack(product(), remaining);
    }

    /** Supply a whole input or fuel stack to an empty slot, consuming the offered stack on success only. */
    public boolean insert(ItemStack offered, boolean fuelSlot) {
        if ((fuelSlot ? fuel : input) != null || offered == null || offered.stackSize <= 0) return false;
        Material item = catalog.identify(offered);
        if (item == null || offered.stackSize > catalog.limit(item)) return false;
        if (fuelSlot) {
            if (catalog.fuel(body, item) == null) return false;
            fuel = offered.copy();
        } else {
            if (catalog.recipe(body, item) == null) return false;
            input = offered.copy();
        }
        offered.stackSize = 0;
        markDirty();
        return true;
    }

    public ItemStack removeSupply(boolean fuelSlot) {
        ItemStack removed = fuelSlot ? fuel : input;
        if (fuelSlot) fuel = null;
        else input = null;
        if (removed != null) markDirty();
        return removed;
    }

    @Override
    public void updateEntity() {
        if (worldObj == null || worldObj.isRemote) return;
        int x = xCoord + front.offsetX;
        int z = zCoord + front.offsetZ;
        Mouth mouth = Mouth.OPEN;
        if (worldObj.getBlock(x, yCoord, z)
            .getMaterial() == net.minecraft.block.material.Material.water) {
            mouth = Mouth.FLOODED;
        } else if (worldObj.isSideSolid(x, yCoord, z, front.getOpposite())) {
            mouth = Mouth.BLOCKED;
        }
        if (tick(mouth)) {
            worldObj.playSoundEffect(x + .5, yCoord + .5, z + .5, "random.fizz", 1F, 1F);
        }
    }

    /** Contract §7.2. Returns a steam event only for a burning furnace extinguished by water. */
    boolean tick(Mouth mouth) {
        Objects.requireNonNull(mouth);
        if (burn != 1 && mouth != Mouth.OPEN) {
            boolean wasBurning = burn > 0;
            if (wasBurning) {
                burn = 0;
                cook = 0;
                markDirty();
            }
            return wasBurning && mouth == Mouth.FLOODED;
        }

        int previousBurn = burn;
        int previousHeat = heat;
        if (burn > 0) burn--;
        else heat = 0;

        Recipe recipe = catalog.recipe(body, catalog.identify(input));
        if (burn == 0) {
            Fuel candidate = catalog.fuel(body, catalog.identify(fuel));
            if (candidate != null && batch(recipe, candidate.heat) > 0) {
                heat = candidate.heat;
                duration = candidate.ticks;
                burn = duration;
                if (--fuel.stackSize == 0) {
                    fuel = candidate == Fuel.LAVA ? catalog.stack(Material.BUCKET, 1) : null;
                }
            }
        }

        int count = burn > 0 ? batch(recipe, heat) : 0;
        if (count == 0) {
            cook = 0;
        } else if (++cook == 200) {
            int total = count + (output == null ? 0 : output.stackSize);
            output = catalog.stack(recipe.productAt(heat), total);
            input.stackSize -= recipe == Recipe.SAND ? 4 : count;
            if (input.stackSize == 0) input = null;
            cook = 0;
        }
        if (previousBurn != burn || previousHeat != heat) markDirty();
        return false;
    }

    private int batch(Recipe recipe, int level) {
        if (recipe == null || level < recipe.heat || (recipe == Recipe.SAND && input.stackSize < 4)) return 0;
        Material product = recipe.productAt(level);
        if (output != null && catalog.identify(output) != product) return 0;
        int space = catalog.limit(product) - (output == null ? 0 : output.stackSize);
        return recipe == Recipe.CLAY ? Math.min(4, Math.min(input.stackSize, space)) : Math.min(1, space);
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        tag.setInteger("Schema", 1);
        tag.setString("Body", body.name());
        tag.setString("Front", front.name());
        tag.setInteger("Heat", heat);
        tag.setInteger("Duration", duration);
        tag.setInteger("Burn", burn);
        tag.setInteger("Cook", cook);
        tag.setTag("Input", catalog.encode(input));
        tag.setTag("Fuel", catalog.encode(fuel));
        tag.setTag("Output", catalog.encode(output));
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        integer(tag, "x");
        integer(tag, "y");
        integer(tag, "z");
        if (integer(tag, "Schema") != 1 || !body.name()
            .equals(tag.getString("Body"))) {
            throw new IllegalArgumentException("Incompatible furnace");
        }
        ForgeDirection facing = horizontal(ForgeDirection.valueOf(tag.getString("Front")));
        int level = integer(tag, "Heat");
        int ticks = integer(tag, "Duration");
        int remaining = integer(tag, "Burn");
        int progress = integer(tag, "Cook");
        if (!validFuelTime(level, ticks, remaining) || progress < 0
            || progress >= 200
            || (remaining == 0 && progress > 0)) throw new IllegalArgumentException("Invalid furnace timers");
        ItemStack in = catalog.decode(tag, "Input");
        ItemStack supply = catalog.decode(tag, "Fuel");
        ItemStack out = catalog.decode(tag, "Output");
        if (in != null && catalog.recipe(body, catalog.identify(in)) == null) {
            throw new IllegalArgumentException("Invalid furnace input");
        }
        Material supplied = catalog.identify(supply);
        if (supply != null && catalog.fuel(body, supplied) == null
            && !(supplied == Material.BUCKET && supply.stackSize == 1
                && catalog.fuel(body, Material.LAVA_BUCKET) != null)) {
            throw new IllegalArgumentException("Invalid fuel");
        }
        if (out != null && !isProduct(catalog.identify(out))) throw new IllegalArgumentException("Invalid product");

        super.readFromNBT(tag);
        front = facing;
        heat = level;
        duration = ticks;
        burn = remaining;
        cook = progress;
        input = in;
        fuel = supply;
        output = out;
    }

    private boolean isProduct(Material material) {
        for (Recipe recipe : Recipe.values()) {
            if (catalog.recipe(body, recipe.input) == null) continue;
            for (int level = recipe.heat; level <= body.maxHeat; level++) {
                if (recipe.productAt(level) == material) return true;
            }
        }
        return false;
    }

    private boolean validFuelTime(int level, int ticks, int remaining) {
        if (remaining < 0 || remaining > ticks || level < 0 || level > body.maxHeat) return false;
        if (ticks == 0) return level == 0;
        for (Fuel source : Fuel.values()) {
            if (source.ticks == ticks && catalog.fuel(body, source.item) != null
                && (source.heat == level || (remaining == 0 && level == 0))) return true;
        }
        return false;
    }

    private static int integer(NBTTagCompound tag, String key) {
        if (!tag.hasKey(key, 3)) throw new IllegalArgumentException("Missing integer " + key);
        return tag.getInteger(key);
    }
}
