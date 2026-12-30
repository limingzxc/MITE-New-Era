package com.github.limingzxc.mitenewera.world.portal;

import static com.github.limingzxc.mitenewera.world.portal.EndPortalBlockAdded.shouldRemove;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class EndPortalBlockAddedTest {

    @Test
    public void dimensionZeroKeepsBlockBeforeBossDefeat() {
        assertFalse(shouldRemove(0, false));
    }

    @Test
    public void dimensionZeroKeepsBlockAfterBossDefeat() {
        assertFalse(shouldRemove(0, true));
    }

    @Test
    public void dimensionOneRequestsRemovalBeforeBossDefeat() {
        assertTrue(shouldRemove(1, false));
    }

    @Test
    public void dimensionOneKeepsBlockAfterBossDefeat() {
        assertFalse(shouldRemove(1, true));
    }

    @Test
    public void negativeDimensionRequestsRemovalBeforeBossDefeat() {
        assertTrue(shouldRemove(-1, false));
    }

    @Test
    public void negativeDimensionKeepsBlockAfterBossDefeat() {
        assertFalse(shouldRemove(-1, true));
    }

    @Test
    public void otherDimensionRequestsRemovalBeforeBossDefeat() {
        assertTrue(shouldRemove(42, false));
    }

    @Test
    public void otherDimensionKeepsBlockAfterBossDefeat() {
        assertFalse(shouldRemove(42, true));
    }
}
