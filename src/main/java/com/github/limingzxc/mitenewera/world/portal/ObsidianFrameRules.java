package com.github.limingzxc.mitenewera.world.portal;

/** G04-08 / ADV-008. Creation eligibility for one already located obsidian portal frame. */
public final class ObsidianFrameRules {

    private ObsidianFrameRules() {}

    public enum Cell {
        OBSIDIAN,
        AIR,
        FIRE,
        SPARK,
        OTHER
    }

    /** Rows run from top to bottom, including the border. Only the four corner samples may be absent. */
    public static boolean canCreate(boolean inEnd, Cell[][] plane) {
        if (inEnd || plane == null || plane.length != 5) {
            return false;
        }
        for (int row = 0; row < plane.length; row++) {
            Cell[] line = plane[row];
            if (line == null || line.length != 4) {
                return false;
            }
            if (row == 0 || row == 4) {
                if (line[1] != Cell.OBSIDIAN || line[2] != Cell.OBSIDIAN) {
                    return false;
                }
            } else if (line[0] != Cell.OBSIDIAN || line[3] != Cell.OBSIDIAN) {
                return false;
            } else if (!allowsOpening(line[1]) || !allowsOpening(line[2])) {
                return false;
            }
        }
        return true;
    }

    private static boolean allowsOpening(Cell cell) {
        return cell == Cell.AIR || cell == Cell.FIRE || cell == Cell.SPARK;
    }
}
