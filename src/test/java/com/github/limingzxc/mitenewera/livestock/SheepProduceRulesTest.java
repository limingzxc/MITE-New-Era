package com.github.limingzxc.mitenewera.livestock;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

import com.github.limingzxc.mitenewera.livestock.SheepProduceRules.GrazingReward;

public class SheepProduceRulesTest {

    @Test
    public void productionCheckClearsTheEntireCounterEvenAtTheEndpoints() {
        assertEquals(0, SheepProduceRules.produceGoods(0));
        assertEquals(0, SheepProduceRules.produceGoods(1));
        assertEquals(0, SheepProduceRules.produceGoods(350));
        assertEquals(0, SheepProduceRules.produceGoods(Integer.MAX_VALUE));
    }

    @Test
    public void negativeProductionIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> SheepProduceRules.produceGoods(-1));
        assertThrows(IllegalArgumentException.class, () -> SheepProduceRules.produceGoods(Integer.MIN_VALUE));
    }

    @Test
    public void grazingAdultRegainsWoolWithoutGrowthAndFoodRemainsUnresolved() {
        GrazingReward reward = SheepProduceRules.grazingReward(false);
        assertFalse(reward.isSheared());
        assertFalse(
            reward.getGrowthRequest()
                .isPresent());
        assertFalse(
            reward.getKnownFoodIncrease()
                .isPresent());
    }

    @Test
    public void grazingLambRegainsWoolAndRequestsGrowthAndFood() {
        GrazingReward reward = SheepProduceRules.grazingReward(true);
        assertFalse(reward.isSheared());
        assertEquals(
            60,
            reward.getGrowthRequest()
                .getAsInt());
        assertEquals(
            .5,
            reward.getKnownFoodIncrease()
                .getAsDouble(),
            0);
    }
}
