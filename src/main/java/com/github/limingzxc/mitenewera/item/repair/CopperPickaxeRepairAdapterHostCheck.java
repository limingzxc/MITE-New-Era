package com.github.limingzxc.mitenewera.item.repair;

import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import com.github.limingzxc.mitenewera.MiteNewEra;
import com.github.limingzxc.mitenewera.content.R196ContentItems;
import com.github.limingzxc.mitenewera.item.HighDurabilityDamageNbt;
import com.github.limingzxc.mitenewera.item.HighDurabilityItem;
import com.github.limingzxc.mitenewera.item.ITransportAuxItem;
import com.github.limingzxc.mitenewera.item.damage.CopperPickaxeItem;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;

import cpw.mods.fml.common.registry.GameRegistry;

/** E04-04. Exercise copper identity and copied real-damage output against registered Forge ItemStacks. */
public final class CopperPickaxeRepairAdapterHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "E04-04-copper-repair-adapter";
    }

    @Override
    public void verify(HostTestContext context) {
        Item pickaxe = GameRegistry.findItem(MiteNewEra.MODID, CopperPickaxeItem.REGISTRY_NAME);
        Item nugget = R196ContentItems.requireItem(R196ContentItems.COPPER_NUGGET);
        require(pickaxe instanceof CopperPickaxeItem, "Registered copper pickaxe missing");
        require(pickaxe.getMaxDamage(new ItemStack(pickaxe)) == 4800, "Copper pickaxe capacity changed");
        require(nugget != null, "Registered copper nugget missing");

        ItemStack target = ((HighDurabilityItem) pickaxe).createStack(1, 0);
        pickaxe.setDamage(target, 3000);
        NBTTagCompound tag = target.getTagCompound();
        tag.setString("adapterFixture", "preserve");
        target.setTagCompound(tag);
        ItemStack before = target.copy();
        ItemStack material = new ItemStack(nugget, 10, 0);
        require(target.getItem() == pickaxe, "Copper-pickaxe fixture lost its registered item identity");
        require(material.getItem() == nugget, "Copper-nugget fixture lost its registered item identity");
        require(
            target.writeToNBT(new NBTTagCompound())
                .getShort("Damage") == 0,
            "Copper-pickaxe fixture has nonzero raw metadata");
        require(pickaxe.getDamage(target) == 3000, "Copper-pickaxe fixture lost its real damage value");
        require(
            ((ITransportAuxItem) pickaxe).getTransportAux(target) == 0,
            "Copper-pickaxe fixture has nonzero transport auxiliary data");
        require(
            material.writeToNBT(new NBTTagCompound())
                .getShort("Damage") == 0,
            "Copper-nugget fixture has nonzero metadata");

        CopperPickaxeRepairAdapter.Preview preview = CopperPickaxeRepairAdapter
            .preview(target, material, 4, new RepairQuoteRules.Context(4f, 2, false, false, true));
        require(
            preview.getStatus() == CopperPickaxeRepairAdapter.Status.READY,
            "Known copper pair must quote, status=" + preview.getStatus()
                + ", reason="
                + (preview.getQuote() == null ? "none"
                    : preview.getQuote()
                        .getReason()));
        require(
            preview.getQuote()
                .getConsumedMaterial() == 2,
            "Repair must consume only full equal repair units");
        require(
            preview.getQuote()
                .getResultDamage() == 600,
            "Unexpected real-damage result");
        ItemStack output = preview.getOutput();
        require(output != null && pickaxe.getDamage(output) == 600, "Copied output lost real damage");
        require(
            "preserve".equals(
                output.getTagCompound()
                    .getString("adapterFixture")),
            "Copied tag was lost");
        require(pickaxe.getDamage(target) == 3000, "Preview mutated its target");
        require(material.stackSize == 10 && ItemStack.areItemStacksEqual(target, before), "Preview changed inputs");

        CopperPickaxeRepairAdapter.Preview missingCost = CopperPickaxeRepairAdapter
            .preview(target, material, 0, new RepairQuoteRules.Context(4f, 2, false, false, true));
        require(
            missingCost.getStatus() == CopperPickaxeRepairAdapter.Status.REPAIR_COST_UNRESOLVED,
            "Unresolved source cost must not receive a guessed default");
        require(missingCost.getOutput() == null, "Unresolved repair cost must not produce a preview output");

        CopperPickaxeRepairAdapter.Preview missingContext = CopperPickaxeRepairAdapter
            .preview(target, material, 4, null);
        require(
            missingContext.getStatus() == CopperPickaxeRepairAdapter.Status.CONTEXT_UNRESOLVED,
            "Missing anvil and player context must remain unresolved");
        require(missingContext.getOutput() == null, "Missing repair context must not produce a preview output");

        CopperPickaxeRepairAdapter.Preview weakAnvil = CopperPickaxeRepairAdapter
            .preview(target, material, 4, new RepairQuoteRules.Context(3f, 2, false, false, true));
        require(
            weakAnvil.getStatus() == CopperPickaxeRepairAdapter.Status.REJECTED && weakAnvil.getQuote()
                .getReason() == RepairQuoteRules.Reason.STATION_MATERIAL_LOW,
            "Anvil below copper material factor must reject");
        require(weakAnvil.getOutput() == null, "Rejected anvil context must not produce a preview output");

        CopperPickaxeRepairAdapter.Preview missingSkill = CopperPickaxeRepairAdapter
            .preview(target, material, 4, new RepairQuoteRules.Context(4f, 2, true, false, true));
        require(
            missingSkill.getQuote()
                .getReason() == RepairQuoteRules.Reason.SKILL_MISSING,
            "Enabled but absent skill must reject");
        require(missingSkill.getOutput() == null, "Missing repair skill must not produce a preview output");

        require(
            CopperPickaxeRepairAdapter
                .preview(
                    target,
                    new ItemStack(R196ContentItems.copperIngot(), 10, 0),
                    4,
                    new RepairQuoteRules.Context(4f, 2, false, false, true))
                .getStatus() == CopperPickaxeRepairAdapter.Status.NOT_APPLICABLE,
            "Copper ingot must not replace the mapped nugget");
        require(
            CopperPickaxeRepairAdapter
                .preview(
                    new ItemStack(Items.iron_pickaxe),
                    material,
                    4,
                    new RepairQuoteRules.Context(4f, 2, false, false, true))
                .getStatus() == CopperPickaxeRepairAdapter.Status.NOT_APPLICABLE,
            "Unmapped vanilla tool must remain outside this adapter");

        ItemStack undamaged = target.copy();
        pickaxe.setDamage(undamaged, 0);
        CopperPickaxeRepairAdapter.Preview noWear = CopperPickaxeRepairAdapter
            .preview(undamaged, material, 4, new RepairQuoteRules.Context(4f, 2, false, false, true));
        require(
            noWear.getStatus() == CopperPickaxeRepairAdapter.Status.REJECTED && noWear.getQuote()
                .getReason() == RepairQuoteRules.Reason.TARGET_NOT_DAMAGED,
            "Undamaged pickaxe must reject");
        require(noWear.getOutput() == null, "Undamaged pickaxe must not produce a preview output");

        CopperPickaxeRepairAdapter.Preview belowQualityPreview = CopperPickaxeRepairAdapter
            .preview(target, material, 4, new RepairQuoteRules.Context(4f, 1, false, false, true));
        require(
            belowQualityPreview.getQuote()
                .getReason() == RepairQuoteRules.Reason.QUALITY_UNSUPPORTED,
            "Quality one must not repair an average-quality pickaxe");
        require(belowQualityPreview.getOutput() == null, "Unsupported quality must not produce a preview output");

        ItemStack stackedTarget = target.copy();
        stackedTarget.stackSize = 2;
        CopperPickaxeRepairAdapter.Preview stackedTargetPreview = CopperPickaxeRepairAdapter
            .preview(stackedTarget, material, 4, new RepairQuoteRules.Context(4f, 2, false, false, true));
        require(
            stackedTargetPreview.getStatus() == CopperPickaxeRepairAdapter.Status.REJECTED
                && stackedTargetPreview.getQuote()
                    .getReason() == RepairQuoteRules.Reason.TARGET_STACKED,
            "Stacked copper pickaxes must reject");
        require(stackedTargetPreview.getOutput() == null, "Stacked copper pickaxes must not produce a preview output");
        require(
            CopperPickaxeRepairAdapter
                .preview(
                    ((HighDurabilityItem) pickaxe).createStack(1, 1),
                    material,
                    4,
                    new RepairQuoteRules.Context(4f, 2, false, false, true))
                .getStatus() == CopperPickaxeRepairAdapter.Status.NOT_APPLICABLE,
            "Nonzero pickaxe auxiliary data must reject");
        require(
            CopperPickaxeRepairAdapter
                .preview(
                    target,
                    new ItemStack(nugget, 10, 1),
                    4,
                    new RepairQuoteRules.Context(4f, 2, false, false, true))
                .getStatus() == CopperPickaxeRepairAdapter.Status.NOT_APPLICABLE,
            "Nonzero copper-nugget metadata must reject");

        ItemStack invalidDamage = target.copy();
        pickaxe.setDamage(invalidDamage, 4801);
        require(
            CopperPickaxeRepairAdapter
                .preview(invalidDamage, material, 4, new RepairQuoteRules.Context(4f, 2, false, false, true))
                .getStatus() == CopperPickaxeRepairAdapter.Status.INVALID_INPUT,
            "Out-of-range real damage must reject without throwing");
        require(
            CopperPickaxeRepairAdapter
                .preview(target, material, 4801, new RepairQuoteRules.Context(4f, 2, false, false, true))
                .getStatus() == CopperPickaxeRepairAdapter.Status.INVALID_INPUT,
            "Repair cost greater than capacity must reject without throwing");

        ItemStack malformedDamage = target.copy();
        malformedDamage.getTagCompound()
            .setString(HighDurabilityDamageNbt.REAL_DAMAGE_KEY, "bad");
        require(
            CopperPickaxeRepairAdapter
                .preview(malformedDamage, material, 4, new RepairQuoteRules.Context(4f, 2, false, false, true))
                .getStatus() == CopperPickaxeRepairAdapter.Status.INVALID_INPUT,
            "Malformed real-damage NBT must reject");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
