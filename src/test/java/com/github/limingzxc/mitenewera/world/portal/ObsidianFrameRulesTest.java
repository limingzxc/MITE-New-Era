package com.github.limingzxc.mitenewera.world.portal;

import static com.github.limingzxc.mitenewera.world.portal.ObsidianFrameRules.Cell.AIR;
import static com.github.limingzxc.mitenewera.world.portal.ObsidianFrameRules.Cell.FIRE;
import static com.github.limingzxc.mitenewera.world.portal.ObsidianFrameRules.Cell.OBSIDIAN;
import static com.github.limingzxc.mitenewera.world.portal.ObsidianFrameRules.Cell.OTHER;
import static com.github.limingzxc.mitenewera.world.portal.ObsidianFrameRules.Cell.SPARK;
import static com.github.limingzxc.mitenewera.world.portal.ObsidianFrameRules.canCreate;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.portal.ObsidianFrameRules.Cell;

/** G04-08 / ADV-008. Each example supplies one complete candidate plane. */
public class ObsidianFrameRulesTest {

    private static Cell[][] emptyFrame() {
        return new Cell[][] { { OBSIDIAN, OBSIDIAN, OBSIDIAN, OBSIDIAN }, { OBSIDIAN, AIR, AIR, OBSIDIAN },
            { OBSIDIAN, AIR, AIR, OBSIDIAN }, { OBSIDIAN, AIR, AIR, OBSIDIAN },
            { OBSIDIAN, OBSIDIAN, OBSIDIAN, OBSIDIAN } };
    }

    @Test
    public void onlyOutsideTheEndCanAnEmptyOpeningQualify() {
        Cell[][] plane = emptyFrame();
        assertTrue(canCreate(false, plane));
        assertFalse(canCreate(true, plane));
    }

    @Test
    public void requiresExactlyFiveRowsOfFourSamples() {
        Cell[][] plane = emptyFrame();
        assertFalse(canCreate(false, Arrays.copyOf(plane, 6)));
        assertFalse(canCreate(false, Arrays.copyOf(plane, 4)));
        assertFalse(canCreate(false, new Cell[4][5]));
        assertFalse(canCreate(false, null));
        for (int row = 0; row < 5; row++) {
            Cell[] original = plane[row];
            plane[row] = Arrays.copyOf(original, 5);
            assertFalse(canCreate(false, plane));
            plane[row] = Arrays.copyOf(original, 3);
            assertFalse(canCreate(false, plane));
            plane[row] = null;
            assertFalse(canCreate(false, plane));
            plane[row] = original;
        }
    }

    @Test
    public void everyNonCornerEdgeCellMustBeObsidian() {
        int[][] required = { { 0, 1 }, { 0, 2 }, { 1, 0 }, { 1, 3 }, { 2, 0 }, { 2, 3 }, { 3, 0 }, { 3, 3 }, { 4, 1 },
            { 4, 2 } };
        for (int[] edge : required) {
            for (Cell replacement : new Cell[] { AIR, FIRE, SPARK, OTHER, null }) {
                Cell[][] plane = emptyFrame();
                plane[edge[0]][edge[1]] = replacement;
                assertFalse("edge " + edge[0] + "," + edge[1] + " = " + replacement, canCreate(false, plane));
            }
        }
    }

    @Test
    public void cornersAreOptionalAndCannotReplaceAnAdjacentEdge() {
        Cell[][] plane = emptyFrame();
        plane[0][0] = AIR;
        plane[0][3] = OTHER;
        plane[4][0] = FIRE;
        plane[4][3] = SPARK;
        assertTrue(canCreate(false, plane));
        plane[0][0] = plane[0][3] = plane[4][0] = plane[4][3] = null;
        assertTrue(canCreate(false, plane));
        plane[0][1] = AIR;
        assertFalse(canCreate(false, plane));
    }

    @Test
    public void everyMixOfAirFireAndSparkIsAllowed() {
        Cell[] allowed = { AIR, FIRE, SPARK };
        for (int pattern = 0; pattern < 729; pattern++) {
            Cell[][] plane = emptyFrame();
            int digits = pattern;
            for (int slot = 0; slot < 6; slot++) {
                plane[1 + slot / 2][1 + slot % 2] = allowed[digits % 3];
                digits /= 3;
            }
            assertTrue("base-3 pattern " + pattern, canCreate(false, plane));
            assertFalse("End, base-3 pattern " + pattern, canCreate(true, plane));
        }
    }

    @Test
    public void checkingDoesNotChangeSuccessfulOrRejectedPlanes() {
        Cell[][] plane = emptyFrame();
        plane[1][2] = FIRE;
        plane[2][1] = SPARK;
        plane[3][1] = FIRE;
        plane[3][2] = SPARK;
        Cell[][] before = Arrays.stream(plane)
            .map(Cell[]::clone)
            .toArray(Cell[][]::new);
        assertTrue(canCreate(false, plane));
        assertArrayEquals(before, plane);
        assertTrue(canCreate(false, plane));
        assertArrayEquals(before, plane);

        plane[3][2] = OTHER;
        before[3][2] = OTHER;
        assertFalse(canCreate(false, plane));
        assertArrayEquals(before, plane);
    }

    @Test
    public void aSingleObstructionAnywhereInTheOpeningBlocksCreation() {
        for (int row = 1; row <= 3; row++) {
            for (int column = 1; column <= 2; column++) {
                for (Cell obstruction : new Cell[] { OBSIDIAN, OTHER, null }) {
                    Cell[][] plane = emptyFrame();
                    plane[row][column] = obstruction;
                    assertFalse("opening " + row + "," + column + " = " + obstruction, canCreate(false, plane));
                }
            }
        }
    }
}
