package com.github.limingzxc.mitenewera.harvest;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class LayeredHardnessTest {

    @Test
    public void grassUsesSharedHardnessAndLevelAndEnvironmentStillAffectProgress() {
        float hardness = LayeredHardness.GRASS_HARDNESS;
        assertEquals(.03f, hardness, 0f);
        assertEquals(16, samples(hardness, 1f, 0));
        assertEquals(13, samples(hardness, 1f, 650));
        assertEquals(77, samples(hardness, 1f / 5f, 0));
    }

    private static int samples(float hardness, float strength, int rawXp) {
        float progress = HarvestHostAdapter.forgeBreakSpeed(hardness, strength, rawXp) / hardness / 30f;
        return (int) Math.ceil(1.0 / progress);
    }

    @Test
    public void snowUsesOneToEightLayersIgnoringTheTopBit() {
        float[] depths = { .1f, .2f, .3f, .4f, .5f, .6f, .7f, .8f };
        for (int i = 0; i < depths.length; i++) {
            assertEquals(depths[i], LayeredHardness.snow(.1f, i), 1e-7f);
            assertEquals(depths[i], LayeredHardness.snow(.1f, i + 8), 1e-7f);
        }
    }

    @Test
    public void vinesCountFacesAndAnOverheadVineHasOneBaseUnit() {
        int[] faces = { 1, 1, 1, 2, 1, 2, 2, 3, 1, 2, 2, 3, 2, 3, 3, 4 };
        for (int meta = 0; meta < faces.length; meta++) {
            assertEquals("metadata " + meta, .2f * faces[meta], LayeredHardness.vine(.2f, meta), 0);
        }
    }

    @Test
    public void baseValuesAreSuppliedByTheHostAndOnlyTheDocumentedBitsContribute() {
        assertEquals(1f, LayeredHardness.snow(.25f, 3), 0);
        assertEquals(1.5f, LayeredHardness.vine(.5f, 0x1b), 0);
        assertEquals(0f, LayeredHardness.snow(0f, 7), 0);
        assertEquals(0f, LayeredHardness.vine(0f, 15), 0);
    }
}
