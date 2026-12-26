package com.github.limingzxc.mitenewera.crafting.trial;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentTranslation;

import com.github.limingzxc.mitenewera.MiteNewEra;
import com.github.limingzxc.mitenewera.content.R196ContentItems;
import com.github.limingzxc.mitenewera.crafting.CraftingRecipe.Stack;
import com.github.limingzxc.mitenewera.crafting.OrderedCraftingRules.Grid;

import cpw.mods.fml.common.registry.GameRegistry;

/** Materialize only changed slots. Plans live within one synchronous server callback. */
public final class TrialInventory {

    private TrialInventory() {}

    public static Item item(String id) {
        switch (id) {
            case "flint":
                return Items.flint;
            case "stick":
                return Items.stick;
            case "leather":
                return Items.leather;
            case "emerald":
                return Items.emerald;
            case "diamond":
                return Items.diamond;
            case "quartz":
                return Items.quartz;
            case "glass_pane":
                return Item.getItemFromBlock(Blocks.glass_pane);
            case "obsidian":
                return Item.getItemFromBlock(Blocks.obsidian);
            case "log":
                return Item.getItemFromBlock(Blocks.log);
            case "planks":
                return Item.getItemFromBlock(Blocks.planks);
            case "sinew":
            case "flint_knife":
            case "copper_pickaxe":
            case "trial_station":
                break;
            default:
                if (!id.endsWith("_bench")) return R196ContentItems.requireItem(id);
        }
        Item registered = GameRegistry.findItem(MiteNewEra.MODID, id);
        if (registered == null) throw new IllegalStateException("Unregistered trial item " + id);
        return registered;
    }

    private static boolean plain(ItemStack stack) {
        return !stack.hasTagCompound() && stack.stackSize > 0 && stack.stackSize <= stack.getMaxStackSize();
    }

    static ChatComponentTranslation label(String id) {
        return label(new ItemStack(item(id)));
    }

    static ChatComponentTranslation label(ItemStack stack) {
        return new ChatComponentTranslation(stack.getUnlocalizedName() + ".name");
    }

    static void message(EntityPlayer player, String key, Object... arguments) {
        player.addChatMessage(new ChatComponentTranslation("mne.craft." + key, arguments));
    }

    private static final class Inputs {

        private static final Map<Item, String> IDS = new IdentityHashMap<>();

        static {
            for (TrialRecipe entry : TrialRecipe.ALL) {
                for (String part : entry.costs.keySet()) IDS.put(item(part), "item:" + part);
            }
        }
    }

    static Grid read(InventoryCrafting matrix) {
        List<Stack> cells = new ArrayList<>(9);
        for (int i = 0; i < 9; i++) {
            ItemStack stack = matrix.getStackInSlot(i);
            if (stack == null) {
                cells.add(null);
            } else {
                String id = Inputs.IDS.get(stack.getItem());
                if (id == null || !plain(stack)) return null;
                int subtype = stack.getItemDamage();
                if (subtype < 0 || subtype > 3 || subtype != 0 && !"item:log".equals(id) && !"item:planks".equals(id))
                    return null;
                cells.add(new Stack(id, subtype, stack.stackSize, 0));
            }
        }
        return new Grid(3, 3, cells);
    }

    /** Reject unmodeled identity, tags and raw auxiliary values instead of stripping them on repair. */
    static TrialRepair repair(InventoryCrafting matrix, TrialRepair previous) {
        int first = -1, second = -1;
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = matrix.getStackInSlot(slot);
            if (stack == null) continue;
            if (second >= 0 || stack.getItem() != item(TrialRecipe.PICKAXE.result)) return null;
            ItemStack canonical = new ItemStack(stack.getItem());
            canonical.setItemDamage(stack.getItemDamage());
            if (!ItemStack.areItemStacksEqual(canonical, stack)) return null;
            if (first < 0) first = slot;
            else second = slot;
        }
        if (second < 0) return null;
        ItemStack a = matrix.getStackInSlot(first);
        ItemStack b = matrix.getStackInSlot(second);
        if (a == b || a.getMaxDamage() != b.getMaxDamage()) return null;
        return TrialRepair.quote(first, a.getItemDamage(), second, b.getItemDamage(), a.getMaxDamage(), previous);
    }

    public static ItemStack output(TrialRecipe entry) {
        return new ItemStack(item(entry.result), entry.recipe.getOutputCount(), entry.outputSubtype);
    }

    static ItemStack output(TrialRecipe entry, TrialRepair repair) {
        ItemStack stack = output(entry);
        if (repair != null) stack.setItemDamage(repair.damage);
        return stack;
    }

    /** Prepare the whole output before consuming any ingredients. Never take inputs from the backpack. */
    static ItemStack[] planOutput(EntityPlayer player, TrialRecipe entry, TrialRepair repair) {
        ItemStack[] after = player.inventory.mainInventory.clone();
        ItemStack output = output(entry, repair);
        int remaining = output.stackSize;
        for (int i = 0; i < after.length && remaining > 0 && output.isStackable(); i++) {
            ItemStack found = after[i];
            if (found == null || !plain(found) || !found.isItemEqual(output)) continue;
            int added = Math.min(found.getMaxStackSize() - found.stackSize, remaining);
            if (added == 0) continue;
            after[i] = found.copy();
            after[i].stackSize += added;
            remaining -= added;
        }
        for (int i = 0; i < after.length && remaining > 0; i++) {
            if (after[i] != null) continue;
            ItemStack stack = output.copy();
            stack.stackSize = Math.min(remaining, stack.getMaxStackSize());
            after[i] = stack;
            remaining -= stack.stackSize;
        }
        return remaining == 0 ? after : null;
    }
}
