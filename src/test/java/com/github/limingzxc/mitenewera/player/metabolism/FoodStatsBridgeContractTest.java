package com.github.limingzxc.mitenewera.player.metabolism;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.github.limingzxc.mitenewera.player.progression.ProgressionBridge;

public class FoodStatsBridgeContractTest {

    @Test
    public void ordinaryLoginUsesAuthoritativeFoodWithoutLaunchFlags() {
        verifyDefaultAndOverrides(FoodStatsBridge.ENABLE_PROPERTY, FoodStatsBridge::isEnabled);
    }

    @Test
    public void ordinaryLoginUsesLevelCapacityWithoutLaunchFlags() {
        verifyDefaultAndOverrides(ProgressionBridge.ENABLE_PROPERTY, ProgressionBridge::isEnabled);
    }

    private static void verifyDefaultAndOverrides(String property, java.util.function.BooleanSupplier enabled) {
        String previous = System.clearProperty(property);
        try {
            assertTrue(property, enabled.getAsBoolean());
            System.setProperty(property, "false");
            assertFalse(property, enabled.getAsBoolean());
            System.setProperty(property, "true");
            assertTrue(property, enabled.getAsBoolean());
        } finally {
            if (previous == null) System.clearProperty(property);
            else System.setProperty(property, previous);
        }
    }
}
