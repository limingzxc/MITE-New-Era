package com.github.limingzxc.mitenewera.item;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import com.github.limingzxc.mitenewera.item.repair.IRejectVanillaRepair;

/**
 * Item adapter for tools whose real damage does not fit in ItemStack's short aux field.
 *
 * <p>
 * The vanilla {@code ItemStack.itemDamage} field remains auxiliary data and is never used
 * as the real durability counter by this adapter. Real damage lives in the root stack tag as
 * an NBT int. This class is a technical sample only; it does not apply MITE damage rules.
 * </p>
 */
public class HighDurabilityItem extends Item implements ITransportAuxItem, IRejectVanillaRepair {

    public static final String AUXILIARY_DATA_KEY = "MNEAuxiliaryData";

    private final int maxRealDamage;

    public HighDurabilityItem(int maxRealDamage) {
        if (maxRealDamage <= 0) {
            throw new IllegalArgumentException("maxRealDamage must be positive");
        }
        this.maxRealDamage = maxRealDamage;

        // Keep vanilla's damageable-item paths active while all actual damage uses our int tag.
        // The sample deliberately cannot stack or enter vanilla repair recipes.
        setMaxDamage(1);
        setMaxStackSize(1);
        setNoRepair();
    }

    /** Creates a sample stack and records its short-field auxiliary value for packet encoding. */
    public ItemStack createStack(int count, int auxiliaryData) {
        if (count != 1) {
            throw new IllegalArgumentException("A high-durability diagnostic tool must have count one");
        }
        if (auxiliaryData < 0 || auxiliaryData > Short.MAX_VALUE) {
            throw new IllegalArgumentException("auxiliaryData must fit the non-negative ItemStack short field");
        }
        ItemStack stack = new ItemStack(this, count, auxiliaryData);
        setNetworkAuxiliaryData(stack, auxiliaryData);
        return stack;
    }

    /** Returns the short-field auxiliary value for the transport bridge. */
    @Override
    public int getTransportAux(ItemStack stack) {
        if (stack == null || stack.getTagCompound() == null
            || !stack.getTagCompound()
                .hasKey(AUXILIARY_DATA_KEY, 3)) {
            return 0;
        }
        return stack.getTagCompound()
            .getInteger(AUXILIARY_DATA_KEY);
    }

    /** Stores the auxiliary value separately from real durability. */
    private void setNetworkAuxiliaryData(ItemStack stack, int auxiliaryData) {
        if (stack == null) {
            throw new IllegalArgumentException("stack cannot be null");
        }
        if (auxiliaryData < 0 || auxiliaryData > Short.MAX_VALUE) {
            throw new IllegalArgumentException("auxiliaryData must fit the non-negative ItemStack short field");
        }
        NBTTagCompound tag = stack.getTagCompound();
        if (auxiliaryData == 0) {
            if (tag == null || !tag.hasKey(AUXILIARY_DATA_KEY)) {
                return;
            }
            tag.removeTag(AUXILIARY_DATA_KEY);
            if (tag.hasNoTags()) {
                stack.setTagCompound(null);
            }
            return;
        }
        if (tag == null) {
            tag = new NBTTagCompound();
            stack.setTagCompound(tag);
        }
        tag.setInteger(AUXILIARY_DATA_KEY, auxiliaryData);
    }

    @Override
    public int getDamage(ItemStack stack) {
        return HighDurabilityDamageNbt.read(stack);
    }

    @Override
    @Deprecated
    public int getDisplayDamage(ItemStack stack) {
        return getDamage(stack);
    }

    @Override
    public void setDamage(ItemStack stack, int damage) {
        HighDurabilityDamageNbt.write(stack, damage);
    }

    @Override
    public int getMaxDamage(ItemStack stack) {
        return maxRealDamage;
    }

    @Override
    public boolean isDamaged(ItemStack stack) {
        return getDamage(stack) > 0;
    }

    @Override
    public boolean showDurabilityBar(ItemStack stack) {
        return isDamaged(stack);
    }

    @Override
    public double getDurabilityForDisplay(ItemStack stack) {
        return (double) getDamage(stack) / (double) getMaxDamage(stack);
    }

    @Override
    public boolean getShareTag() {
        // PacketBuffer carries item NBT in addition to its legacy short damage field.
        return true;
    }
}
