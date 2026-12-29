package com.github.limingzxc.mitenewera.player.metabolism;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FoodStatsBridgeContractTest {

    @Test
    public void ordinaryWorldUsesTheServerAuthorityAndExplicitControlStillWorks() {
        String previous = System.getProperty(FoodStatsBridge.ENABLE_PROPERTY);
        try {
            System.clearProperty(FoodStatsBridge.ENABLE_PROPERTY);
            assertTrue(FoodStatsBridge.isEnabled());
            System.setProperty(FoodStatsBridge.ENABLE_PROPERTY, "false");
            assertFalse(FoodStatsBridge.isEnabled());
            System.setProperty(FoodStatsBridge.ENABLE_PROPERTY, "true");
            assertTrue(FoodStatsBridge.isEnabled());
        } finally {
            if (previous == null) System.clearProperty(FoodStatsBridge.ENABLE_PROPERTY);
            else System.setProperty(FoodStatsBridge.ENABLE_PROPERTY, previous);
        }
    }
}
