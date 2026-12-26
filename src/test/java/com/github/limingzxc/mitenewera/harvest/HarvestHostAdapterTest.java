package com.github.limingzxc.mitenewera.harvest;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import org.junit.Test;

import com.github.limingzxc.mitenewera.harvest.HarvestRules.Target;

public class HarvestHostAdapterTest {

    @Test
    public void forgeSpeedCompensatesForTheHostDivisorOnceAfterLevelAndEnvironment() {
        float gravel = .6f;
        assertEquals(1f / (512f * gravel), HarvestHostAdapter.forgeBreakSpeed(gravel, 1f, 0) / gravel / 30f, 1e-8f);
        // Level ten and a shovel while airborne. Forge already divided by five before dispatch.
        assertEquals(
            6f / 5f * 1.2f / (512f * gravel),
            HarvestHostAdapter.forgeBreakSpeed(gravel, 6f / 5f, 650) / gravel / 30f,
            1e-8f);
        assertEquals(7f / (512f * 2.5f), HarvestHostAdapter.forgeBreakSpeed(2.5f, 7f, 0) / 2.5f / 30f, 1e-8f);
        assertEquals(0f, HarvestHostAdapter.forgeBreakSpeed(gravel, 0f, 0), 0f);
        assertEquals(0f, HarvestHostAdapter.forgeBreakSpeed(gravel, Float.NaN, 0), 0f);
        assertEquals(1f, HarvestHostAdapter.forgeBreakSpeed(.25f, 100f, 0) / .25f / 30f, 0f);
    }

    @Test
    public void blockVersionUsesIdAndMetadataAndIsImmutable() {
        HarvestHostAdapter.BlockVersion stone = new HarvestHostAdapter.BlockVersion(1, 0);
        HarvestHostAdapter.BlockVersion same = new HarvestHostAdapter.BlockVersion(1, 0);
        HarvestHostAdapter.BlockVersion variant = new HarvestHostAdapter.BlockVersion(1, 1);
        assertEquals(stone, same);
        assertEquals(stone.hashCode(), same.hashCode());
        assertNotEquals(stone, variant);
        assertEquals(1, stone.getBlockId());
        assertEquals(0, stone.getMetadata());
    }

    @Test
    public void targetMappingCannotBeReusedAcrossMetadataOrPhysicalFactChanges() {
        Target metadataZero = target(0, 1.5f);
        Target sameFacts = target(0, 1.5f);
        Target metadataOne = target(1, 1.5f);
        Target changedHardness = target(0, 2.0f);
        assertEquals(metadataZero, sameFacts);
        assertNotEquals(metadataZero, metadataOne);
        assertNotEquals(metadataZero, changedHardness);
    }

    private static Target target(int metadata, float hardness) {
        return new Target("block:test:variant", metadata, "material:rock", hardness, 0, true, false, false, false);
    }
}
