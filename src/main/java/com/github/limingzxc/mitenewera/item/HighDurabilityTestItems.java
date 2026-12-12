package com.github.limingzxc.mitenewera.item;

import net.minecraft.item.Item;

import cpw.mods.fml.common.event.FMLServerStartingEvent;
import cpw.mods.fml.common.registry.GameRegistry;

/** Explicitly enabled diagnostic content, with no recipe or creative-tab entry. */
public final class HighDurabilityTestItems {

    public static final String SAMPLE_NAME = "host_test_high_durability";
    private static HighDurabilityItem sample;

    private HighDurabilityTestItems() {}

    public static synchronized void registerIfEnabled() {
        if (!Boolean.getBoolean("mitenewera.enableHostTests") || sample != null) return;
        sample = new HighDurabilityItem(268800);
        sample.setUnlocalizedName("mitenewera.hostTestHighDurability");
        sample.setTextureName("minecraft:iron_pickaxe");
        GameRegistry.registerItem(sample, SAMPLE_NAME);
    }

    public static void registerCommand(FMLServerStartingEvent event) {
        if (sample != null) event.registerServerCommand(new HighDurabilitySampleCommand());
    }

    public static HighDurabilityItem sample() {
        if (sample == null || Item.getIdFromItem(sample) < 0) {
            throw new IllegalStateException(
                "Enable mitenewera.enableHostTests on both server and client before startup");
        }
        return sample;
    }
}
