package com.github.limingzxc.mitenewera.harvest;

import java.util.IdentityHashMap;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.ForgeHooks;

import com.github.limingzxc.mitenewera.item.damage.CopperPickaxeItem;
import com.google.common.reflect.Reflection;

/** Bind only the exact registered ores, on both sides, after the mod's ore registrations. */
public final class OreBlocks {

    private static final Map<Block, OreHardness> ORES = new IdentityHashMap<>();

    private OreBlocks() {}

    public static void register() {
        // ForgeHooks initializes its vanilla harvest levels lazily. Run that before binding our levels.
        Reflection.initialize(ForgeHooks.class);
        for (OreHardness ore : OreHardness.values()) {
            if (ore == OreHardness.ADAMANTIUM) continue; // Defined in GATHER-004, no block registered yet.
            Block block = Block.getBlockFromName(ore.registryName);
            if (block == null || block == Blocks.air || ORES.put(block, ore) != null) {
                throw new IllegalStateException("Missing or duplicate mining target " + ore.registryName);
            }
            // DIFF-P-064. Clear the old resistance first. Forge setHardness raises it to 5H internally,
            // and getExplosionResistance divides that stored value by five.
            block.setResistance(0f);
            block.setHardness(ore.target.getHardness());
            block.setHarvestLevel("pickaxe", ore.target.getMinimumHarvestLevel());
        }
    }

    public static OreHardness get(Block block) {
        return ORES.get(block);
    }

    /** EQUIP-002. Keep the R196 levels for gold and iron local to these ores. */
    public static boolean canHarvest(Block block, int metadata, ItemStack held) {
        OreHardness ore = get(block);
        if (ore == null || !ore.supportsMetadata(metadata) || held == null || held.stackSize <= 0) return false;
        if (held.getItem() instanceof CopperPickaxeItem) {
            return held.getItem()
                .getDigSpeed(held, block, metadata) > 0;
        }
        int level = held.getItem() == Items.golden_pickaxe ? 2
            : held.getItem() == Items.iron_pickaxe ? 3
                : held.getItem()
                    .getHarvestLevel(held, "pickaxe");
        return level >= ore.target.getMinimumHarvestLevel();
    }
}
