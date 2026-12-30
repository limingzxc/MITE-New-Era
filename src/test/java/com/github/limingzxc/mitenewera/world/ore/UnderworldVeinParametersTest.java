package com.github.limingzxc.mitenewera.world.ore;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import java.util.Arrays;
import java.util.Collection;

import org.junit.Test;
import org.junit.runner.JUnitCore;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;

import com.github.limingzxc.mitenewera.world.ore.OreAttemptRules.Resource;

/** WORLD-014. Check each Underworld row independently, before any size calculation. */
@RunWith(Parameterized.class)
public class UnderworldVeinParametersTest {

    public static void main(String[] args) {
        JUnitCore.main(UnderworldVeinParametersTest.class.getName());
    }

    @Parameterized.Parameters(name = "offset={0}")
    public static Collection<Integer> offsets() {
        return Arrays.asList(0, 120, 1);
    }

    private final int offset;

    public UnderworldVeinParametersTest(int offset) {
        this.offset = offset;
    }

    @Test
    public void dirt() {
        assertAbsent(Resource.DIRT);
    }

    @Test
    public void gravel() {
        assertParameters(Resource.GRAVEL, 32, false);
    }

    @Test
    public void coal() {
        assertAbsent(Resource.COAL);
    }

    @Test
    public void copper() {
        assertParameters(Resource.COPPER, 6, true);
    }

    @Test
    public void silver() {
        assertParameters(Resource.SILVER, 6, true);
    }

    @Test
    public void gold() {
        assertParameters(Resource.GOLD, 4, true);
    }

    @Test
    public void iron() {
        assertParameters(Resource.IRON, 6, true);
    }

    @Test
    public void mithril() {
        assertParameters(Resource.MITHRIL, 3, true);
    }

    @Test
    public void adamantium() {
        assertParameters(Resource.ADAMANTIUM, 3, true);
    }

    @Test
    public void infestedStone() {
        if (offset == 0) {
            assertAbsent(Resource.INFESTED_STONE);
        } else {
            assertParameters(Resource.INFESTED_STONE, 3, false);
        }
    }

    @Test
    public void redstone() {
        assertParameters(Resource.REDSTONE, 5, false);
    }

    @Test
    public void diamond() {
        assertParameters(Resource.DIAMOND, 3, false);
    }

    @Test
    public void lapisLazuli() {
        assertParameters(Resource.LAPIS_LAZULI, 3, false);
    }

    private void assertAbsent(Resource resource) {
        assertFalse(
            UnderworldVeinParameters.lookup(resource, offset)
                .isPresent());
    }

    private void assertParameters(Resource resource, int baseBlocks, boolean scaleByDepth) {
        UnderworldVeinParameters parameters = UnderworldVeinParameters.lookup(resource, offset)
            .orElseThrow(() -> new AssertionError("Missing parameters for " + resource));
        assertEquals(baseBlocks, parameters.getBaseBlocks());
        assertEquals(scaleByDepth, parameters.isDepthScalingEnabled());
    }
}
