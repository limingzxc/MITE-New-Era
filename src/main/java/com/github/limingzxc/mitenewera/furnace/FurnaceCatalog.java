package com.github.limingzxc.mitenewera.furnace;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

/**
 * SMELT-001/002, DIFF-P-018/019/041/050. The isolated recipe set binds ordinary, untagged
 * stack templates explicitly. Missing bindings never fall back to vanilla recipes or fuel.
 */
public final class FurnaceCatalog {

    public enum Body {

        CLAY(1),
        HARDENED_CLAY(1),
        SANDSTONE(1),
        COBBLESTONE(2),
        OBSIDIAN(3),
        NETHERRACK(4);

        final int maxHeat;

        Body(int maxHeat) {
            this.maxHeat = maxHeat;
        }

        boolean accepts(Material material) {
            return this != CLAY || !material.large;
        }
    }

    public enum Material {

        SAND(true),
        SANDSTONE(true),
        GLASS(true),
        CLAY_BALL(false),
        BRICK(false),
        DOUGH(false),
        BREAD(false),
        COPPER_ORE(true),
        COPPER_INGOT(false),
        IRON_ORE(true),
        IRON_INGOT(false),
        MITHRIL_ORE(true),
        MITHRIL_INGOT(false),
        ADAMANTIUM_ORE(true),
        ADAMANTIUM_INGOT(false),
        CHARCOAL(false),
        COAL(false),
        LAVA_BUCKET(false),
        BUCKET(false),
        BLAZE_ROD(false),
        STICK(false),
        LOG_OAK(true),
        LOG_SPRUCE(true),
        LOG_BIRCH(true),
        LOG_JUNGLE(true),
        PLANK_OAK(true),
        PLANK_SPRUCE(true),
        PLANK_BIRCH(true),
        PLANK_JUNGLE(true),
        BEEF(false),
        STEAK(false),
        PORK(false),
        COOKED_PORK(false),
        CHICKEN(false),
        COOKED_CHICKEN(false),
        LAMB(false),
        COOKED_LAMB(false),
        WOODEN_DOOR(true);

        final boolean large;

        Material(boolean large) {
            this.large = large;
        }
    }

    enum Fuel {

        CHARCOAL(Material.CHARCOAL, 1, 1600),
        COAL(Material.COAL, 2, 1600),
        LAVA(Material.LAVA_BUCKET, 3, 3200),
        BLAZE(Material.BLAZE_ROD, 4, 2400),
        STICK(Material.STICK, 1, 100),
        LOG_OAK(Material.LOG_OAK, 1, 1600),
        LOG_SPRUCE(Material.LOG_SPRUCE, 1, 1600),
        LOG_BIRCH(Material.LOG_BIRCH, 1, 1600),
        LOG_JUNGLE(Material.LOG_JUNGLE, 1, 1600),
        PLANK_OAK(Material.PLANK_OAK, 1, 400),
        PLANK_SPRUCE(Material.PLANK_SPRUCE, 1, 400),
        PLANK_BIRCH(Material.PLANK_BIRCH, 1, 400),
        PLANK_JUNGLE(Material.PLANK_JUNGLE, 1, 400),
        DOOR(Material.WOODEN_DOOR, 1, 400);

        final Material item;
        final int heat;
        final int ticks;

        Fuel(Material item, int heat, int ticks) {
            this.item = item;
            this.heat = heat;
            this.ticks = ticks;
        }
    }

    enum Recipe {

        SAND(Material.SAND, 1, Material.SANDSTONE),
        SANDSTONE(Material.SANDSTONE, 2, Material.GLASS),
        CLAY(Material.CLAY_BALL, 1, Material.BRICK),
        DOUGH(Material.DOUGH, 1, Material.BREAD),
        BEEF(Material.BEEF, 1, Material.STEAK),
        PORK(Material.PORK, 1, Material.COOKED_PORK),
        CHICKEN(Material.CHICKEN, 1, Material.COOKED_CHICKEN),
        LAMB(Material.LAMB, 1, Material.COOKED_LAMB),
        OAK(Material.LOG_OAK, 1, Material.CHARCOAL),
        SPRUCE(Material.LOG_SPRUCE, 1, Material.CHARCOAL),
        BIRCH(Material.LOG_BIRCH, 1, Material.CHARCOAL),
        JUNGLE(Material.LOG_JUNGLE, 1, Material.CHARCOAL),
        COPPER(Material.COPPER_ORE, 2, Material.COPPER_INGOT),
        IRON(Material.IRON_ORE, 2, Material.IRON_INGOT),
        MITHRIL(Material.MITHRIL_ORE, 3, Material.MITHRIL_INGOT),
        ADAMANTIUM(Material.ADAMANTIUM_ORE, 4, Material.ADAMANTIUM_INGOT);

        final Material input;
        final int heat;
        final Material product;

        Recipe(Material input, int heat, Material product) {
            this.input = input;
            this.heat = heat;
            this.product = product;
        }

        Material productAt(int level) {
            return this == SAND && level >= 2 ? Material.GLASS : product;
        }
    }

    private final Map<Material, ItemStack> templates = new EnumMap<>(Material.class);

    public FurnaceCatalog(Map<Material, ItemStack> bindings) {
        for (Map.Entry<Material, ItemStack> entry : bindings.entrySet()) {
            Material key = Objects.requireNonNull(entry.getKey());
            ItemStack stack = entry.getValue();
            if (stack == null || stack.getItem() == null
                || stack.stackSize != 1
                || stack.hasTagCompound()
                || stack.getItemDamage() < 0
                || stack.getMaxStackSize() < 1
                || stack.getMaxStackSize() > 64
                || identify(stack) != null) {
                throw new IllegalArgumentException("Invalid or ambiguous furnace template for " + key);
            }
            templates.put(key, stack.copy());
        }
    }

    Material identify(ItemStack stack) {
        if (stack == null || stack.hasTagCompound()) return null;
        for (Map.Entry<Material, ItemStack> entry : templates.entrySet()) {
            if (entry.getValue()
                .isItemEqual(stack)) return entry.getKey();
        }
        return null;
    }

    int limit(Material item) {
        ItemStack stack = templates.get(item);
        if (stack == null) return 0;
        switch (item) {
            case LAVA_BUCKET:
                return 1;
            case COAL:
                return Math.min(16, stack.getMaxStackSize());
            case COPPER_INGOT:
            case IRON_INGOT:
            case MITHRIL_INGOT:
            case ADAMANTIUM_INGOT:
                return Math.min(8, stack.getMaxStackSize());
            default:
                return stack.getMaxStackSize();
        }
    }

    ItemStack stack(Material item, int count) {
        if (count <= 0 || count > limit(item)) throw new IllegalArgumentException("Invalid count for " + item);
        ItemStack copy = templates.get(item)
            .copy();
        copy.stackSize = count;
        return copy;
    }

    Recipe recipe(Body body, Material item) {
        if (!templates.containsKey(item) || !body.accepts(item)) return null;
        for (Recipe recipe : Recipe.values()) {
            if (recipe.input == item && templates.containsKey(recipe.product)
                && (recipe != Recipe.SAND || templates.containsKey(Material.GLASS))) return recipe;
        }
        return null;
    }

    Fuel fuel(Body body, Material item) {
        if (!templates.containsKey(item) || !body.accepts(item)) return null;
        for (Fuel fuel : Fuel.values()) {
            if (fuel.item == item && fuel.heat <= body.maxHeat
                && (fuel != Fuel.LAVA || templates.containsKey(Material.BUCKET))) return fuel;
        }
        return null;
    }

    /** Schema 1 represents only exact template matches, including their bound subtype. */
    NBTTagCompound encode(ItemStack stack) {
        NBTTagCompound tag = new NBTTagCompound();
        if (stack != null) {
            tag.setString("Material", identify(stack).name());
            tag.setInteger("Count", stack.stackSize);
        }
        return tag;
    }

    ItemStack decode(NBTTagCompound parent, String key) {
        if (!parent.hasKey(key, 10)) throw new IllegalArgumentException("Missing slot " + key);
        NBTTagCompound tag = parent.getCompoundTag(key);
        if (tag.hasNoTags()) return null;
        if (!tag.hasKey("Material", 8) || !tag.hasKey("Count", 3)
            || tag.func_150296_c()
                .size() != 2) {
            throw new IllegalArgumentException("Invalid slot " + key);
        }
        return stack(Material.valueOf(tag.getString("Material")), tag.getInteger("Count"));
    }
}
