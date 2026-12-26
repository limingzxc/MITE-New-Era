package com.github.limingzxc.mitenewera.item.damage;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.github.limingzxc.mitenewera.harvest.HarvestRules;
import com.github.limingzxc.mitenewera.harvest.OreHardness;
import com.github.limingzxc.mitenewera.item.damage.ItemDamageRules.ItemState;
import com.github.limingzxc.mitenewera.item.damage.ItemDamageRules.MaterialFacts;
import com.github.limingzxc.mitenewera.item.damage.ItemDamageRules.OwnerFacts;
import com.github.limingzxc.mitenewera.item.damage.ItemDamageRules.Result;
import com.github.limingzxc.mitenewera.item.damage.ItemDamageRules.SourceFacts;

public class CopperWearPolicyTest {

    @Test
    public void pickaxeRejectsUnknownBlocksAndOresAboveCopperLevel() {
        HarvestRules.Tool tool = CopperWearPolicy.PICKAXE;
        assertEquals(2, tool.getHarvestLevel());
        assertFalse(tool.isEffective(ore("mitenewera:copper_ore", 3)));
        assertFalse(tool.isEffective(ore("other:copper_ore", 2)));
        assertFalse(tool.isEffective(ore("minecraft:stone", 0)));
        assertFalse(tool.isEffective(ore("minecraft:redstone_ore", 2)));
        for (OreHardness ore : new OreHardness[] { OreHardness.EMERALD, OreHardness.MITHRIL, OreHardness.DIAMOND,
            OreHardness.ADAMANTIUM }) {
            HarvestRules.Preview preview = preview(ore);
            assertEquals(HarvestRules.Admission.HARVEST_LEVEL_LOW, preview.getAdmission());
            assertEquals(0f, preview.getCalculatedProgress(), 0f);
            assertEquals(
                0,
                HarvestRules.planCompletion(preview, true, true, true, false)
                    .getRequestedItemDamage());
        }
    }

    @Test
    public void eachLevelTwoOreUsesItsOwnHardnessForProgressAndWear() {
        checkMining(OreHardness.COAL, 1.2f, 120);
        checkMining(OreHardness.GOLD, 2.4f, 240);
        checkMining(OreHardness.COPPER, 2.5f, 250);
        checkMining(OreHardness.SILVER, 2.5f, 250);
        checkMining(OreHardness.IRON, 3f, 300);
        checkMining(OreHardness.LAPIS, 3f, 300);
        checkMining(OreHardness.QUARTZ, 3f, 300);
    }

    private static HarvestRules.Preview preview(OreHardness ore) {
        return HarvestRules.previewSurvival(
            ore.target,
            CopperWearPolicy.PICKAXE,
            new HarvestRules.Modifiers(0, -1, -1, false, false, true, true, 0));
    }

    private static void checkMining(OreHardness ore, float hardness, int damage) {
        HarvestRules.Preview preview = preview(ore);
        assertTrue(ore.name(), preview.isAllowed());
        assertEquals(ore.name(), 7f, preview.getStrength(), 0f);
        assertEquals(ore.name(), 7f / (512 * hardness), preview.getCalculatedProgress(), 0.0000001f);
        assertEquals(
            ore.name(),
            damage,
            HarvestRules.planCompletion(preview, true, true, true, false)
                .getRequestedItemDamage());
        assertEquals(
            0,
            HarvestRules.planCompletion(preview, false, true, true, false)
                .getRequestedItemDamage());
        assertEquals(
            0,
            HarvestRules.planCompletion(preview, true, true, false, false)
                .getRequestedItemDamage());
        assertEquals(
            0,
            HarvestRules.planCompletion(preview, true, true, true, true)
                .getRequestedItemDamage());
    }

    private static HarvestRules.Target ore(String id, int level) {
        return new HarvestRules.Target("block:" + id, "material:rock", 2.5f, level, true, false, false, false);
    }

    @Test
    public void averagePickaxeRequiresOneLiveItemBelowItsInternalMaximum() {
        assertEquals(4800, CopperWearPolicy.CAPACITY);
        assertTrue(CopperWearPolicy.isLive(1, 0));
        assertTrue(CopperWearPolicy.isLive(1, 4799));
        assertFalse(CopperWearPolicy.isLive(1, 4800));
        assertFalse(CopperWearPolicy.isLive(1, -1));
        assertFalse(CopperWearPolicy.isLive(0, 0));
        assertFalse(CopperWearPolicy.isLive(2, 0));
    }

    @Test
    public void unbreakingUsesFiveLevelsEvenOnAThreeLevelHost() {
        assertEquals(0f, CopperWearPolicy.unbreakingFraction(-1), 0f);
        assertEquals(0f, CopperWearPolicy.unbreakingFraction(0), 0f);
        assertEquals(0.2f, CopperWearPolicy.unbreakingFraction(1), 0f);
        assertEquals(0.6f, CopperWearPolicy.unbreakingFraction(3), 0f);
        assertEquals(1f, CopperWearPolicy.unbreakingFraction(5), 0f);
        assertEquals(1f, CopperWearPolicy.unbreakingFraction(6), 0f);
    }

    @Test
    public void provisionalHostCostCanBreakExactlyOrLeaveOnePointAfterResistance() {
        assertEquals(2, CopperWearPolicy.MELEE_COST);
        Result broken = strike(0, () -> { throw new AssertionError("No unbreaking should not draw"); });
        assertTrue(broken.isDestroyed());
        assertEquals(2, broken.getActualDamage());
        assertEquals(1500, broken.pickupBlockMillisAfterConversion(true));
        assertEquals(0, broken.pickupBlockMillisAfterConversion(false));
        int[] calls = { 0 };
        Result damaged = strike(5, () -> calls[0]++ == 0 ? 0.749f : 0.75f);
        assertEquals(2, calls[0]);
        assertFalse(damaged.isDestroyed());
        assertEquals(4799, damaged.getDamage());
        assertEquals(1, damaged.getActualDamage());
    }

    @Test
    public void monotonicDeadlineExpiresAtTheBoundaryEvenAcrossLongWraparound() {
        long now = Long.MAX_VALUE - 1;
        assertTrue(CopperWearPolicy.stillBlocked(now, now + 2));
        assertTrue(CopperWearPolicy.stillBlocked(now + 1, now + 2));
        assertFalse(CopperWearPolicy.stillBlocked(now + 2, now + 2));
        assertFalse(CopperWearPolicy.stillBlocked(now + 3, now + 2));
    }

    private static Result strike(int level, ItemDamageRules.RandomSource random) {
        return ItemDamageRules.evaluate(
            new ItemState(CopperWearPolicy.CAPACITY, 4798, 1, CopperWearPolicy.unbreakingFraction(level)),
            CopperWearPolicy.MELEE_COST,
            new SourceFacts(false, false, false, false),
            new MaterialFacts(true, false, true),
            new OwnerFacts(true, false, false, true, false),
            random);
    }
}
