package com.github.limingzxc.mitenewera.content;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;

import com.github.limingzxc.mitenewera.MiteNewEra;
import com.github.limingzxc.mitenewera.content.ContentCatalog.Availability;
import com.github.limingzxc.mitenewera.content.ContentCatalog.ItemDefinition;

import cpw.mods.fml.common.registry.GameRegistry;

/** The explicitly reviewed ordinary-material subset; definitions alone never activate other items. */
public final class R196ContentItems {

    public static final String COPPER_INGOT = "copper_ingot";
    public static final String COPPER_NUGGET = "copper_nugget";
    public static final String SILVER_NUGGET = "silver_nugget";
    public static final String MITHRIL_NUGGET = "mithril_nugget";
    public static final String ADAMANTIUM_NUGGET = "adamantium_nugget";
    public static final String FLINT_FRAGMENT = "flint_fragment";
    public static final String OBSIDIAN_FRAGMENT = "obsidian_fragment";
    public static final String EMERALD_SHARD = "emerald_shard";
    public static final String DIAMOND_SHARD = "diamond_shard";
    public static final String QUARTZ_SHARD = "quartz_shard";

    private static Map<String, Item> registeredItems;

    private R196ContentItems() {}

    /** Called from common preInit on both physical sides. Registration failures abort startup. */
    public static synchronized void register() {
        if (registeredItems != null) return;
        Map<String, ItemDefinition> definitions = new LinkedHashMap<String, ItemDefinition>(
            registrationDefinitions(R196MinimalContent.create()));
        definitions.putAll(gravelRegistrationDefinitions(R196GravelMaterialContent.create()));
        for (String name : definitions.keySet()) {
            if (GameRegistry.findItem(MiteNewEra.MODID, name) != null) {
                throw new IllegalStateException("Content registry name is already occupied: " + name);
            }
        }
        Map<String, Item> pending = new LinkedHashMap<String, Item>();
        for (Map.Entry<String, ItemDefinition> entry : definitions.entrySet()) {
            String name = entry.getKey();
            Item material = COPPER_INGOT.equals(name) || COPPER_NUGGET.equals(name) ? new CopperMaterial() : new Item();
            Item item = material.setMaxStackSize(
                entry.getValue()
                    .getKnownStackLimit()
                    .getAsInt())
                .setUnlocalizedName(MiteNewEra.MODID + "." + name)
                .setCreativeTab(CreativeTabs.tabMaterials)
                .setTextureName(texture(name));
            pending.put(name, item);
        }
        for (Map.Entry<String, Item> entry : pending.entrySet()) {
            GameRegistry.registerItem(entry.getValue(), entry.getKey());
            if (GameRegistry.findItem(MiteNewEra.MODID, entry.getKey()) != entry.getValue()) {
                throw new IllegalStateException("Content registration did not retain item identity: " + entry.getKey());
            }
        }
        // Publish only the complete set. Forge registration has no general rollback; any exception is fatal.
        registeredItems = Collections.unmodifiableMap(pending);
    }

    public static Item copperIngot() {
        return requireItem(COPPER_INGOT);
    }

    public static Item copperNugget() {
        return requireItem(COPPER_NUGGET);
    }

    public static synchronized Item requireItem(String registryName) {
        if (registeredItems == null) throw new IllegalStateException("R196 content has not been registered");
        Item item = registeredItems.get(registryName);
        if (item == null) throw new IllegalArgumentException("Not a registered R196 material: " + registryName);
        return item;
    }

    private static final class CopperMaterial extends Item {

        @Override
        @cpw.mods.fml.relauncher.SideOnly(cpw.mods.fml.relauncher.Side.CLIENT)
        public int getColorFromItemStack(net.minecraft.item.ItemStack stack, int pass) {
            return this == copperNugget() ? 0xff8d60 : 0xff9961;
        }
    }

    private static String texture(String name) {
        if (COPPER_INGOT.equals(name)) return "minecraft:iron_ingot";
        if (name.endsWith("_nugget")) return "minecraft:gold_nugget";
        if (EMERALD_SHARD.equals(name)) return "minecraft:emerald";
        if (DIAMOND_SHARD.equals(name)) return "minecraft:diamond";
        if (QUARTZ_SHARD.equals(name)) return "minecraft:quartz";
        return "minecraft:flint";
    }

    /**
     * The item-only gravel bundle does not activate unsourced equipment material profiles. Keep this explicit
     * allowlist separate from the older copper catalog and require every selected item's sourced identity.
     */
    static Map<String, ItemDefinition> gravelRegistrationDefinitions(Map<String, ItemDefinition> candidates) {
        if (candidates == null) throw new IllegalArgumentException("Gravel material definitions are required");
        String[] names = { SILVER_NUGGET, MITHRIL_NUGGET, ADAMANTIUM_NUGGET, FLINT_FRAGMENT, OBSIDIAN_FRAGMENT,
            EMERALD_SHARD, DIAMOND_SHARD, QUARTZ_SHARD };
        String[] materials = { "silver", "mithril", "adamantium", "flint", "obsidian", "emerald", "diamond", "quartz" };
        Map<String, ItemDefinition> selected = new LinkedHashMap<String, ItemDefinition>();
        for (int index = 0; index < names.length; index++) {
            String name = names[index];
            ItemDefinition definition = candidates.get(name);
            if (definition == null || definition.getEvidence()
                .getAvailability() != Availability.ACTIVE || !("item:" + name).equals(definition.getId())) {
                throw new IllegalArgumentException("Gravel material definition is absent or unavailable: " + name);
            }
            if (!Collections.singletonList("material:" + materials[index])
                .equals(definition.getMaterialIds())
                || definition.getFoodId() != null
                || !definition.getKnownStackLimit()
                    .isPresent()
                || definition.getKnownStackLimit()
                    .getAsInt() != 64) {
                throw new IllegalArgumentException("Expected sourced ordinary stack64 gravel material: " + name);
            }
            selected.put(name, definition);
        }
        return Collections.unmodifiableMap(selected);
    }

    /** Pure preflight shared by registration and JUnit; no Item is created here. */
    static Map<String, ItemDefinition> registrationDefinitions(ContentCatalog catalog) {
        if (catalog == null) throw new IllegalArgumentException("Content catalog is required");
        Map<String, ItemDefinition> selected = new LinkedHashMap<String, ItemDefinition>();
        for (String name : new String[] { COPPER_INGOT, COPPER_NUGGET }) {
            ItemDefinition definition = catalog.requireActiveItem("item:" + name);
            catalog.requireActiveMaterial("material:copper");
            if (!Collections.singletonList("material:copper")
                .equals(definition.getMaterialIds()) || definition.getFoodId() != null) {
                throw new IllegalArgumentException("Expected an ordinary copper material: " + definition.getId());
            }
            int limit = definition.getKnownStackLimit()
                .getAsInt();
            if (limit < 1 || limit > 64) {
                throw new IllegalArgumentException("Material stack limit exceeds host range: " + definition.getId());
            }
            selected.put(name, definition);
        }
        return Collections.unmodifiableMap(selected);
    }
}
