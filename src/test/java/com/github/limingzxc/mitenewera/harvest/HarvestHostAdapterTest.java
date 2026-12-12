package com.github.limingzxc.mitenewera.harvest;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import org.junit.Test;

import com.github.limingzxc.mitenewera.harvest.HarvestRules.Target;

public class HarvestHostAdapterTest {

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
