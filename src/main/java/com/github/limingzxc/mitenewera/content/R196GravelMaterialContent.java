package com.github.limingzxc.mitenewera.content;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import com.github.limingzxc.mitenewera.content.ContentCatalog.Availability;
import com.github.limingzxc.mitenewera.content.ContentCatalog.Evidence;
import com.github.limingzxc.mitenewera.content.ContentCatalog.ItemDefinition;

/**
 * Sourced ordinary item identities and stack limits needed by the gravel tree. This is deliberately an item
 * bundle, not a full material/equipment catalog: it does not invent tool, quality or damage properties.
 */
public final class R196GravelMaterialContent {

    public static final String VERSION = "r196-gravel-materials-2026-12-13";
    private static final String REFERENCE = "docs/reference/mite-r196-2026-12-11/docs/";

    private R196GravelMaterialContent() {}

    public static Map<String, ItemDefinition> create() {
        Map<String, ItemDefinition> definitions = new LinkedHashMap<String, ItemDefinition>();
        add(definitions, "silver_nugget", "silver", "silverNugget", "ItemNugget");
        add(definitions, "mithril_nugget", "mithril", "mithrilNugget", "ItemNugget");
        add(definitions, "adamantium_nugget", "adamantium", "adamantiumNugget", "ItemNugget");
        add(definitions, "flint_fragment", "flint", "chipFlint", "ItemShard");
        add(definitions, "obsidian_fragment", "obsidian", "shardObsidian", "ItemShard");
        add(definitions, "emerald_shard", "emerald", "shardEmerald", "ItemShard");
        add(definitions, "diamond_shard", "diamond", "shardDiamond", "ItemShard");
        add(definitions, "quartz_shard", "quartz", "shardNetherQuartz", "ItemShard");
        return Collections.unmodifiableMap(definitions);
    }

    private static void add(Map<String, ItemDefinition> definitions, String name, String material, String symbol,
        String sourceClass) {
        Evidence evidence = new Evidence(
            Availability.ACTIVE,
            ContentCatalog.RULESET_SCOPE,
            Arrays.asList(
                "docs/reference/C01-04-gravel-material-source.md",
                REFERENCE + "03-采集制造与装备.md",
                REFERENCE + "differences/02-采集生产方块与自动化差异.md",
                "R196 net.minecraft.Item." + symbol + " -> " + sourceClass + "(Material." + material + ")",
                "R196 net.minecraft." + sourceClass + ".<init>: setMaxStackSize(64)"),
            Arrays.asList("GATHER-001", "DIFF-P-031", "DIFF-P-051"),
            Collections.<String>emptyList(),
            Arrays.asList(
                "C01-04-D01: stable project IDs; ordinary item identity/stack64 only, no recipes or gravel drops",
                "C01-04-D02: material IDs identify sourced substances; no full equipment material profile activated"));
        definitions.put(
            name,
            new ItemDefinition("item:" + name, evidence, 64, Collections.singletonList("material:" + material), null));
    }
}
