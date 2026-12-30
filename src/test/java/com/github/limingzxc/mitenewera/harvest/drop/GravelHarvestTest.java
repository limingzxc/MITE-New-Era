package com.github.limingzxc.mitenewera.harvest.drop;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import com.github.limingzxc.mitenewera.harvest.drop.GravelDropRules.OrdinaryReason;
import com.github.limingzxc.mitenewera.harvest.drop.GravelDropRules.SpecialDrop;

public class GravelHarvestTest {

    @Test
    public void onlyExactNetherMetadataConvertsTheCopperLeaf() {
        for (int meta = 0; meta <= 15; meta++) {
            if (meta == 1) continue;
            int[] sequence = { 2, 0, 1 };
            int[] index = { 0 };
            assertEquals(
                meta == 2 ? SpecialDrop.GOLD_NUGGET : SpecialDrop.COPPER_NUGGET,
                GravelHarvest.select(meta, 0, bound -> sequence[index[0]++])
                    .getSpecialDrop());
        }
    }

    @Test
    public void roadDelegationIsDistinctFromPlayerKeepingGravel() {
        assertEquals(
            OrdinaryReason.VILLAGE_ROAD,
            GravelHarvest.select(1, 4, bound -> { throw new AssertionError("Road consumed a special roll"); })
                .getOrdinaryReason());
        assertEquals(OrdinaryReason.RANDOM_ROLL, GravelHarvest.select(0, 4, bound -> {
            assertEquals(6, bound);
            return 3;
        })
            .getOrdinaryReason());
    }

    @Test
    public void standaloneQueriesDoNotClaimPlayerDrops() {
        assertNull(GravelHarvest.takeDrops(0, 0));
        assertNull(GravelHarvest.takeDrops(2, 3));
    }
}
