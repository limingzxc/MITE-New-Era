package com.github.limingzxc.mitenewera.livestock;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.util.Arrays;
import java.util.List;

import org.junit.Test;

public class LivestockHandFeedItemTest {

    @Test
    public void onlyCowsAndSheepAcceptWheat() {
        assertAcceptedOnlyBy(LivestockHandFeedItem.WHEAT, LivestockBreedingRules.COW, LivestockBreedingRules.SHEEP);
    }

    @Test
    public void onlyChickensAcceptSeeds() {
        assertAcceptedOnlyBy(LivestockHandFeedItem.SEEDS, LivestockBreedingRules.CHICKEN);
    }

    @Test
    public void onlyPigsAcceptCarrots() {
        assertAcceptedOnlyBy(LivestockHandFeedItem.CARROT, LivestockBreedingRules.PIG);
    }

    @Test
    public void onlyPigsAcceptBrownMushrooms() {
        assertAcceptedOnlyBy(LivestockHandFeedItem.BROWN_MUSHROOM, LivestockBreedingRules.PIG);
    }

    @Test
    public void environmentalSourcesAreRejectedByAll() {
        assertAcceptedOnlyBy(LivestockHandFeedItem.GRASS);
        assertAcceptedOnlyBy(LivestockHandFeedItem.TALL_GRASS);
        assertAcceptedOnlyBy(LivestockHandFeedItem.PLANT_YELLOW);
    }

    @Test
    public void otherItemsAreRejectedByAll() {
        assertAcceptedOnlyBy(LivestockHandFeedItem.OTHER);
    }

    @Test
    public void missingSpeciesIsInvalid() {
        assertThrows(NullPointerException.class, () -> LivestockHandFeedItem.WHEAT.isAcceptedBy(null));
    }

    private static void assertAcceptedOnlyBy(LivestockHandFeedItem item, LivestockBreedingRules... expected) {
        List<LivestockBreedingRules> accepted = Arrays.asList(expected);
        for (LivestockBreedingRules species : LivestockBreedingRules.values()) {
            assertEquals(item + " for " + species, accepted.contains(species), item.isAcceptedBy(species));
        }
    }
}
