package com.github.limingzxc.mitenewera.production.kiln;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityHopper;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.ForgeDirection;

import com.github.limingzxc.mitenewera.production.kiln.KilnSmelting.Input;
import com.github.limingzxc.mitenewera.production.kiln.KilnSmelting.Product;

/** Three fixed, untagged slots. Only a hopper immediately below can pull one product. */
public final class CopperKilnTile extends TileEntity {

    private enum Mouth {
        UNLOADED,
        WATER,
        BLOCKED,
        CLEAR
    }

    private KilnSmelting state = new KilnSmelting();
    private final KilnReward reward;
    private InventoryBasic slots;
    private boolean refreshing;

    public CopperKilnTile() {
        // The design package does not specify an rewards for these products.
        this(0);
    }

    CopperKilnTile(int experiencePerItem) {
        reward = new KilnReward(experiencePerItem);
    }

    /** Forge otherwise invalidates the open client window on a lit-bit or facing update. */
    @Override
    public boolean shouldRefresh(Block oldBlock, Block newBlock, int oldMeta, int newMeta, World world, int x, int y,
        int z) {
        return oldBlock != newBlock;
    }

    int outputCount() {
        return state.outputCount;
    }

    void awardPickup(EntityPlayer player, int before) {
        if (worldObj.isRemote) return;
        int amount = reward.experience(before, state.outputCount);
        if (amount > 0) player.addExperience(amount);
    }

    /** Called from the native pull phase, after redstone and cooldown checks. */
    public boolean pullInto(TileEntityHopper hopper) {
        if (worldObj.isRemote || isInvalid()
            || hopper.isInvalid()
            || hopper.getWorldObj() != worldObj
            || hopper.xCoord != xCoord
            || hopper.yCoord + 1 != yCoord
            || hopper.zCoord != zCoord
            || worldObj.getTileEntity(xCoord, yCoord - 1, zCoord) != hopper
            || !outputReady()) return false;
        // Offer one item to the real destination. A rejected offer never edits the source.
        ItemStack offer = new ItemStack(KilnStacks.item(state.output));
        if (TileEntityHopper.func_145889_a(hopper, offer, -1) != null) return false;
        int before = state.outputCount--;
        refreshSlots();
        markDirty();
        int amount = reward.experience(before, state.outputCount);
        if (amount > 0) {
            ForgeDirection face = CopperKiln.front(getBlockMetadata());
            EntityXPOrb orb = new EntityXPOrb(
                worldObj,
                xCoord + face.offsetX + .5,
                yCoord + .5,
                zCoord + face.offsetZ + .5,
                amount);
            orb.motionX = KilnReward.orbMotion(orb.motionX);
            orb.motionY = KilnReward.orbMotion(orb.motionY);
            orb.motionZ = KilnReward.orbMotion(orb.motionZ);
            worldObj.spawnEntityInWorld(orb);
        }
        return true;
    }

    boolean outputReady() {
        return state.outputCount > 0;
    }

    int cook() {
        return state.cook;
    }

    int burn() {
        return state.burn;
    }

    /** All viewers use the same stacks. Only server-side edits may change the persisted counts. */
    InventoryBasic slots() {
        if (slots == null) {
            slots = new InventoryBasic("tile.mitenewera.copper_kiln.name", false, 3);
            refreshSlots();
            slots.func_110134_a(inventory -> {
                if (refreshing || worldObj.isRemote || isInvalid()) return;
                ItemStack input = slots.getStackInSlot(0);
                ItemStack fuel = slots.getStackInSlot(1);
                ItemStack product = slots.getStackInSlot(2);
                state.changeInput(input == null ? Input.COPPER : KilnStacks.input(input.getItem()), count(0));
                state.fuelCount = count(1);
                state.fuelHeat = fuel == null ? FurnaceFuel.COAL.heat : KilnStacks.fuel(fuel).heat;
                state.outputCount = count(2);
                if (product != null) state.output = KilnStacks.product(product.getItem());
                if (!state.canSmelt(state.heat)) state.cook = 0;
                markDirty();
            });
        }
        return slots;
    }

    private int count(int slot) {
        ItemStack current = slots.getStackInSlot(slot);
        return current == null ? 0 : current.stackSize;
    }

    private void refreshSlots() {
        if (slots == null) return;
        refreshing = true;
        try {
            for (int i = 0; i < 3; i++) {
                ItemStack expected = KilnStacks.contents(state, i);
                if (!ItemStack.areItemStacksEqual(slots.getStackInSlot(i), expected)) {
                    slots.setInventorySlotContents(i, expected);
                }
            }
        } finally {
            refreshing = false;
        }
    }

    private Mouth inspect(ForgeDirection front) {
        int x = xCoord + front.offsetX;
        int z = zCoord + front.offsetZ;
        if (!worldObj.blockExists(x, yCoord, z)) return Mouth.UNLOADED;
        if (worldObj.getBlock(x, yCoord, z)
            .getMaterial() == Material.water) return Mouth.WATER;
        return worldObj.isSideSolid(x, yCoord, z, front.getOpposite()) ? Mouth.BLOCKED : Mouth.CLEAR;
    }

    @Override
    public void updateEntity() {
        if (worldObj.isRemote || isInvalid()) return;
        int meta = getBlockMetadata();
        if (state.burn == 0 && state.heat == 0
            && (state.fuelCount == 0 || !state.canSmelt(state.fuelHeat))
            && (meta & CopperKiln.LIT) == 0) return;

        ForgeDirection front = CopperKiln.front(meta);
        Mouth mouth = inspect(front);
        if (mouth == Mouth.UNLOADED) return;
        if (mouth == Mouth.WATER && state.burn > 1 && worldObj instanceof WorldServer) {
            ((WorldServer) worldObj).func_147487_a(
                "largesmoke",
                xCoord + front.offsetX + 0.5,
                yCoord + 0.5,
                zCoord + front.offsetZ + 0.5,
                8,
                0.2,
                0.2,
                0.2,
                0.02);
        }
        boolean blocked = mouth != Mouth.CLEAR;
        if (!blocked || state.burn > 0 || state.heat > 0) {
            int fuelBefore = state.fuelCount;
            int outputBefore = state.outputCount;
            state.tick(blocked);
            if (fuelBefore != state.fuelCount || outputBefore != state.outputCount) refreshSlots();
            worldObj.markTileEntityChunkModified(xCoord, yCoord, zCoord, this);
        }
        int appearance = state.burn > 0 ? meta | CopperKiln.LIT : meta & ~CopperKiln.LIT;
        if (appearance != meta) worldObj.setBlockMetadataWithNotify(xCoord, yCoord, zCoord, appearance, 2);
    }

    void interact(EntityPlayer player) {
        if (isInvalid()) return;
        ItemStack held = player.getHeldItem();
        int before = state.outputCount;
        String hint = held == null ? extract(player) : insert(player, held);
        if (hint == null) {
            refreshSlots();
            markDirty();
            player.inventory.markDirty();
            awardPickup(player, before);
        }
        if (hint == null || held == null) {
            if (inspect(CopperKiln.front(getBlockMetadata())) != Mouth.CLEAR) hint = "blocked";
            else if (state.outputCount == KilnSmelting.OUTPUT_LIMIT) hint = "output";
            else if (state.inputCount > 0) {
                int availableHeat = state.burn > 0 ? state.heat : state.fuelHeat;
                if (state.inputCount < state.input.cost) hint = "batch";
                else if (state.fuelCount == 0 && state.burn == 0) hint = "fuel";
                else if (availableHeat < state.input.minimumHeat) hint = "low";
                else if (!state.canSmelt(availableHeat)) hint = "output";
            }
        }
        player.addChatComponentMessage(
            new ChatComponentTranslation(
                "mitenewera.kiln.status",
                state.inputCount,
                state.fuelCount,
                state.outputCount,
                state.cook,
                state.burn));
        if (hint != null) player.addChatComponentMessage(new ChatComponentTranslation("mitenewera.kiln." + hint));
    }

    private String insert(EntityPlayer player, ItemStack held) {
        Item item = held.getItem();
        if (KilnStacks.fuelDecision(held) == FurnaceBody.FuelDecision.TOO_HOT) return "hot";
        if (KilnStacks.accepts(0, held)) {
            Input type = KilnStacks.input(item);
            if (state.inputCount > 0 && state.input != type) return "mixed";
            if (state.inputCount >= held.getMaxStackSize()) return "full";
            state.changeInput(type, state.inputCount + 1);
        } else if (KilnStacks.accepts(1, held)) {
            int fuelHeat = KilnStacks.fuel(held).heat;
            if (state.fuelCount > 0 && state.fuelHeat != fuelHeat) return "mixed";
            if (state.fuelCount >= KilnStacks.FUEL_LIMIT) return "full";
            state.fuelHeat = fuelHeat;
            state.fuelCount++;
        } else return "help";
        player.inventory.decrStackSize(player.inventory.currentItem, 1);
        return null;
    }

    /** The empty selected slot is the guaranteed destination even with a full backpack. */
    private String extract(EntityPlayer player) {
        ItemStack result;
        if (!player.isSneaking() && state.outputCount > 0) {
            result = KilnStacks.contents(state, 2);
            state.outputCount = 0;
        } else if (player.isSneaking() && state.inputCount > 0) {
            result = KilnStacks.contents(state, 0);
            state.inputCount = state.cook = 0;
        } else if (player.isSneaking() && state.fuelCount > 0) {
            result = KilnStacks.contents(state, 1);
            state.fuelCount = 0;
        } else return "help";
        player.inventory.setInventorySlotContents(player.inventory.currentItem, result);
        return null;
    }

    ItemStack[] drain() {
        ItemStack[] drops = { KilnStacks.contents(state, 0), KilnStacks.contents(state, 1),
            KilnStacks.contents(state, 2) };
        state = new KilnSmelting();
        refreshSlots();
        return drops;
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        tag.setInteger("Version", 2);
        tag.setString("InputKind", state.input.name());
        tag.setString("OutputKind", state.output.name());
        tag.setInteger("FuelHeat", state.fuelHeat);
        // Preserve the original count keys for existing tools. Version 1 implied copper, coal and ingots.
        tag.setInteger("Ore", state.inputCount);
        tag.setInteger("Coal", state.fuelCount);
        tag.setInteger("Ingots", state.outputCount);
        tag.setInteger("Burn", state.burn);
        tag.setInteger("Duration", state.duration);
        tag.setInteger("Heat", state.heat);
        tag.setInteger("Cook", state.cook);
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        int version = integer(tag, "Version");
        KilnSmelting restored = new KilnSmelting();
        if (version == 2) {
            restored.input = Input.valueOf(tag.getString("InputKind"));
            restored.output = Product.valueOf(tag.getString("OutputKind"));
            restored.fuelHeat = integer(tag, "FuelHeat");
        } else if (version != 1 || integer(tag, "Heat") == 1
            || tag.hasKey("InputKind")
            || tag.hasKey("OutputKind")
            || tag.hasKey("FuelHeat")) {
                throw new IllegalArgumentException("Invalid or unknown kiln schema");
            }
        restored.inputCount = integer(tag, "Ore");
        restored.fuelCount = integer(tag, "Coal");
        restored.outputCount = integer(tag, "Ingots");
        restored.burn = integer(tag, "Burn");
        restored.duration = integer(tag, "Duration");
        restored.heat = integer(tag, "Heat");
        restored.cook = integer(tag, "Cook");
        restored.validate(
            new ItemStack(KilnStacks.item(restored.input)).getMaxStackSize(),
            new ItemStack(Items.coal).getMaxStackSize());
        super.readFromNBT(tag);
        state = restored;
        refreshSlots();
    }

    private static int integer(NBTTagCompound tag, String key) {
        if (!tag.hasKey(key, 3)) throw new IllegalArgumentException("Missing or invalid copper kiln " + key);
        return tag.getInteger(key);
    }
}
