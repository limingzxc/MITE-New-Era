package com.github.limingzxc.mitenewera.world.terrain;

/** G04-10 / WORLD-012. Both operations take an unshifted template layer. */
public final class UnderworldTemplate {

    private static final int HEIGHT = 128;
    private static final int WATER_LEVEL = 24;
    private static final int Y_OFFSET = 120;

    private UnderworldTemplate() {}

    public enum Material {
        STONE,
        STILL_WATER,
        AIR
    }

    public static Material materialAt(int templateY, double density) {
        checkLayer(templateY);
        if (!Double.isFinite(density)) {
            throw new IllegalArgumentException("Density must be finite");
        }
        if (density > 0.0) {
            return Material.STONE;
        }
        return templateY < WATER_LEVEL ? Material.STILL_WATER : Material.AIR;
    }

    public static int worldY(int templateY) {
        checkLayer(templateY);
        return templateY + Y_OFFSET;
    }

    private static void checkLayer(int templateY) {
        if (templateY < 0 || templateY >= HEIGHT) {
            throw new IllegalArgumentException("Template Y outside [0, " + HEIGHT + "): " + templateY);
        }
    }
}
