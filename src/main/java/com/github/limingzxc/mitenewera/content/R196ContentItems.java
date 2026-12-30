package com.github.limingzxc.mitenewera.content;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.OptionalInt;

import net.minecraft.block.Block;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;

import com.github.limingzxc.mitenewera.MiteNewEra;
import com.github.limingzxc.mitenewera.content.ContentCatalog.Availability;
import com.github.limingzxc.mitenewera.content.ContentCatalog.ItemDefinition;

import cpw.mods.fml.common.registry.GameRegistry;

/** Active crafting materials, including aliases for items owned by vanilla. */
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
        Map<String, Item> pending = new LinkedHashMap<>();
        Map<String, OptionalInt> limits = materialLimits();
        for (String name : limits.keySet()) {
            if (GameRegistry.findItem(MiteNewEra.MODID, name) != null
                || GameRegistry.findBlock(MiteNewEra.MODID, name) != null) {
                throw new IllegalStateException("Content registry name is already occupied: " + name);
            }
        }
        pending.put("gold_ingot", Items.gold_ingot);
        pending.put("gold_nugget", Items.gold_nugget);
        pending.put("iron_ingot", Items.iron_ingot);
        pending.put("gold_block", Item.getItemFromBlock(Blocks.gold_block));
        pending.put("iron_block", Item.getItemFromBlock(Blocks.iron_block));
        for (Metal metal : Metal.values()) {
            String name = metal.key + "_block";
            if (pending.containsKey(name)) continue;
            Block block = new MetalStorageBlock(metal);
            GameRegistry.registerBlock(block, name);
            Item item = Item.getItemFromBlock(block);
            if (GameRegistry.findBlock(MiteNewEra.MODID, name) != block || item == null
                || GameRegistry.findItem(MiteNewEra.MODID, name) != item) {
                throw new IllegalStateException("Wrong storage block registration: " + name);
            }
            pending.put(name, item);
        }
        limits.forEach((name, limit) -> {
            Item item = pending.get(name);
            if (item == null) {
                item = new Item().setUnlocalizedName(MiteNewEra.MODID + "." + name)
                    .setCreativeTab(CreativeTabs.tabMaterials)
                    .setTextureName(texture(name));
                GameRegistry.registerItem(item, name);
                if (GameRegistry.findItem(MiteNewEra.MODID, name) != item) {
                    throw new IllegalStateException("Content registration did not retain item identity: " + name);
                }
                pending.put(name, item);
            }
            // Shards and fragments keep Forge defaults where the design supplies no cap.
            limit.ifPresent(item::setMaxStackSize);
        });
        VillagerMetalTrades.register();
        // Publish only the complete set. Forge registration has no general rollback; any exception is fatal.
        registeredItems = Collections.unmodifiableMap(pending);
    }

    static Map<String, OptionalInt> materialLimits() {
        Map<String, OptionalInt> limits = new LinkedHashMap<>();
        registrationDefinitions(R196MinimalContent.create())
            .forEach((name, definition) -> limits.put(name, definition.getKnownStackLimit()));
        for (GravelMaterials material : GravelMaterials.registrationPlan()) {
            if (limits.putIfAbsent(material.registryName(), material.stackLimit()) != null) {
                throw new IllegalStateException("Duplicate material " + material.registryName());
            }
        }
        limits.put("glass_shard", OptionalInt.empty());
        // DIFF-P-051. Keep copper and gravel identities, and reject conflicting caps before registration.
        for (Metal metal : Metal.values()) {
            addLimit(limits, metal.key + "_ingot", 8);
            addLimit(limits, metal.key + "_nugget", 64);
            addLimit(limits, metal.key + "_chain", 8);
            addLimit(limits, metal.key + "_block", 4);
        }
        return Collections.unmodifiableMap(limits);
    }

    private static void addLimit(Map<String, OptionalInt> limits, String name, int limit) {
        OptionalInt value = OptionalInt.of(limit);
        OptionalInt existing = limits.putIfAbsent(name, value);
        if (existing != null && !existing.equals(value)) throw new IllegalStateException("Conflicting cap: " + name);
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

    private static String texture(String name) {
        // Retain the original ten aliases. The remaining sprites ship in the minecraft namespace.
        String domain = COPPER_INGOT.equals(name) || COPPER_NUGGET.equals(name)
            || GravelMaterials.registrationPlan()
                .stream()
                .anyMatch(drop -> name.equals(drop.registryName())) ? MiteNewEra.MODID : "minecraft";
        int split = name.lastIndexOf('_');
        String material = name.substring(0, split);
        switch (name.substring(split + 1)) {
            case "ingot":
                return domain + ":ingots/" + material;
            case "chain":
                return domain + ":chains/" + material;
            case "nugget":
                return domain + ":nuggets/" + material;
            case "fragment":
            case "shard":
                return domain + ":shards/" + material;
            default:
                throw new IllegalArgumentException("No imported material texture: " + name);
        }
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
