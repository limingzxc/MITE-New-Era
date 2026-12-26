package com.github.limingzxc.mitenewera.item.repair;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import com.github.limingzxc.mitenewera.MiteNewEra;
import com.github.limingzxc.mitenewera.content.R196ContentItems;
import com.github.limingzxc.mitenewera.item.HighDurabilityDamageNbt;
import com.github.limingzxc.mitenewera.item.HighDurabilityItem;
import com.github.limingzxc.mitenewera.item.ITransportAuxItem;
import com.github.limingzxc.mitenewera.item.damage.CopperPickaxeItem;

import cpw.mods.fml.common.registry.GameRegistry;

/** Read-only ItemStack adapter for the registered ordinary copper-pickaxe material-repair branch. */
public final class CopperPickaxeRepairAdapter {

    private static final String PICKAXE_ID = "item:mitenewera:copper_pickaxe";
    private static final String NUGGET_ID = "item:mitenewera:copper_nugget";
    private static final String COPPER_MATERIAL_ID = "material:copper";
    private static final float COPPER_DURABILITY_FACTOR = 4.0f;
    private static final int AVERAGE_QUALITY = 2;

    public enum Status {
        NOT_APPLICABLE,
        INVALID_INPUT,
        REPAIR_COST_UNRESOLVED,
        CONTEXT_UNRESOLVED,
        REJECTED,
        READY
    }

    private CopperPickaxeRepairAdapter() {}

    /**
     * Quotes a strictly identified copper pickaxe/copper nugget pair and constructs a copied preview.
     * The caller supplies repairCost and anvil/player capability facts. An unknown cost or context
     * never falls back to a value guessed by this adapter. No input, inventory, XP or anvil is changed.
     */
    public static Preview preview(ItemStack target, ItemStack material, int repairCost,
        RepairQuoteRules.Context context) {
        if (target == null || material == null) return new Preview(Status.NOT_APPLICABLE, null, null);
        Item pickaxe = GameRegistry.findItem(MiteNewEra.MODID, CopperPickaxeItem.REGISTRY_NAME);
        Item nugget = GameRegistry.findItem(MiteNewEra.MODID, R196ContentItems.COPPER_NUGGET);
        if (pickaxe == null || nugget == null || target.getItem() != pickaxe || material.getItem() != nugget) {
            return new Preview(Status.NOT_APPLICABLE, null, null);
        }
        if (repairCost < 1) return new Preview(Status.REPAIR_COST_UNRESOLVED, null, null);
        if (context == null) return new Preview(Status.CONTEXT_UNRESOLVED, null, null);
        if (!(pickaxe instanceof ITransportAuxItem)) return new Preview(Status.NOT_APPLICABLE, null, null);

        int auxiliary = ((ITransportAuxItem) pickaxe).getTransportAux(target);
        if (rawAuxiliaryData(target) != 0 || auxiliary != 0 || rawAuxiliaryData(material) != 0) {
            return new Preview(Status.NOT_APPLICABLE, null, null);
        }
        if (target.stackSize < 1 || material.stackSize < 1) return new Preview(Status.INVALID_INPUT, null, null);
        int maxDamage = target.getMaxDamage();
        int damage = pickaxe.getDamage(target);
        if (maxDamage < 1 || damage < 0
            || damage > maxDamage
            || repairCost > maxDamage
            || !hasValidIntegerTag(target, HighDurabilityItem.AUXILIARY_DATA_KEY)
            || !hasValidIntegerTag(target, HighDurabilityDamageNbt.REAL_DAMAGE_KEY)) {
            return new Preview(Status.INVALID_INPUT, null, null);
        }
        if (readIntegerTag(target, HighDurabilityItem.AUXILIARY_DATA_KEY) != 0
            || readIntegerTag(target, HighDurabilityDamageNbt.REAL_DAMAGE_KEY) < 0) {
            return new Preview(Status.INVALID_INPUT, null, null);
        }
        RepairQuoteRules.ItemFacts targetFacts = new RepairQuoteRules.ItemFacts(
            PICKAXE_ID,
            "aux:" + auxiliary,
            COPPER_MATERIAL_ID,
            COPPER_DURABILITY_FACTOR,
            target.stackSize,
            maxDamage,
            damage,
            repairCost,
            AVERAGE_QUALITY,
            true,
            false,
            target.isItemEnchanted(),
            false);
        RepairQuoteRules.ItemFacts materialFacts = new RepairQuoteRules.ItemFacts(
            NUGGET_ID,
            "subtype:" + material.getItemDamage(),
            COPPER_MATERIAL_ID,
            COPPER_DURABILITY_FACTOR,
            material.stackSize,
            0,
            0,
            0,
            0,
            false,
            false,
            false,
            false);
        RepairQuoteRules.Quote quote = RepairQuoteRules.quoteMaterial(targetFacts, materialFacts, context);
        if (!quote.canStart()) return new Preview(Status.REJECTED, quote, null);

        ItemStack output = target.copy();
        pickaxe.setDamage(output, quote.getResultDamage());
        return new Preview(Status.READY, quote, output);
    }

    private static boolean hasValidIntegerTag(ItemStack stack, String key) {
        return stack.getTagCompound() == null || !stack.getTagCompound()
            .hasKey(key)
            || stack.getTagCompound()
                .hasKey(key, 3);
    }

    private static int rawAuxiliaryData(ItemStack stack) {
        return stack.writeToNBT(new net.minecraft.nbt.NBTTagCompound())
            .getShort("Damage");
    }

    private static int readIntegerTag(ItemStack stack, String key) {
        return stack.getTagCompound() == null || !stack.getTagCompound()
            .hasKey(key, 3) ? 0
                : stack.getTagCompound()
                    .getInteger(key);
    }

    public static final class Preview {

        private final Status status;
        private final RepairQuoteRules.Quote quote;
        private final ItemStack output;

        private Preview(Status status, RepairQuoteRules.Quote quote, ItemStack output) {
            this.status = status;
            this.quote = quote;
            this.output = output;
        }

        public Status getStatus() {
            return status;
        }

        public RepairQuoteRules.Quote getQuote() {
            return quote;
        }

        public ItemStack getOutput() {
            return output == null ? null : output.copy();
        }
    }
}
