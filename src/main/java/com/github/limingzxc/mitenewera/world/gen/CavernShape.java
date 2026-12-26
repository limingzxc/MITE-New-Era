package com.github.limingzxc.mitenewera.world.gen;

import java.util.Arrays;
import java.util.Random;

/** W-073..075. A shape is shared by all sixteen chunk slices. Zero is air, one is wall. */
final class CavernShape {

    static final int HEIGHT = 48;
    private static final int WIDTH = 64;
    private static final int LAYER = WIDTH * WIDTH;
    private static final int VOLUME = LAYER * HEIGHT;
    private static final int[] DIRECTIONS = { 1, -1, WIDTH, -WIDTH, LAYER, -LAYER };

    final boolean mycelium;
    final int lowest;
    private final byte[] cells;

    private CavernShape(byte[] cells, boolean mycelium) {
        this.cells = cells;
        this.mycelium = mycelium;
        int first = 0;
        while (first < cells.length && cells[first] != 0) first++;
        lowest = first / LAYER;
    }

    boolean air(int x, int y, int z) {
        return cells[index(x, y, z)] == 0;
    }

    private static int index(int x, int y, int z) {
        return x + z * WIDTH + y * LAYER;
    }

    static CavernShape create(long seed, boolean mycelium, boolean legacy) {
        Random random = new Random(seed);
        if (legacy) {
            random.nextInt(200);
            random.nextInt(2);
            random = new Random(random.nextLong());
        } else {
            random.nextInt();
        }

        int shellRounds = 0;
        int interiorRounds = 0;
        int finalRounds = 0;
        switch (random.nextInt(3)) {
            case 0:
                shellRounds = 2;
                interiorRounds = 8 + random.nextInt(57);
                break;
            case 1:
                shellRounds = random.nextInt(3);
                int total = 8 + random.nextInt(57);
                interiorRounds = random.nextInt(total + 1);
                finalRounds = total - interiorRounds;
                if (shellRounds + finalRounds < 2) {
                    interiorRounds -= 2;
                    finalRounds += 2;
                }
                break;
            default:
                finalRounds = 8 + random.nextInt(57);
        }

        byte[] scratch = new byte[VOLUME];
        byte[] shell = growShell(random, mycelium || random.nextBoolean(), scratch);
        smooth(shell, scratch, shellRounds);
        byte[] cells = new byte[VOLUME];
        fillInterior(cells, random, mycelium, legacy);
        smooth(cells, scratch, interiorRounds);
        for (int i = 0; i < VOLUME; i++) cells[i] |= shell[i];
        smooth(cells, scratch, finalRounds);
        closePits(cells);
        return new CavernShape(cells, mycelium);
    }

    private static byte[] growShell(Random random, boolean raised, byte[] scratch) {
        byte[] shell = new byte[VOLUME];
        Arrays.fill(shell, (byte) 1);
        for (int x = 16; x < 48; x++) {
            for (int z = 16; z < 48; z++) {
                if ((x - 32) * (x - 32) + (z - 32) * (z - 32) > 256) continue;
                for (int y = raised ? 24 : 16; y <= 31; y++) shell[index(x, y, z)] = 0;
            }
        }

        for (int round = 0; round < 32; round++) {
            System.arraycopy(shell, 0, scratch, 0, VOLUME);
            for (int x = 1; x < WIDTH - 1; x++) {
                for (int z = 1; z < WIDTH - 1; z++) {
                    int start = index(x, 0, z);
                    for (int y = 1; y < HEIGHT - 1; y++) {
                        int pos = start + y * LAYER;
                        if (scratch[pos] == 0) shell[pos + DIRECTIONS[random.nextInt(6)]] = 0;
                    }
                }
            }
        }
        return shell;
    }

    private static void fillInterior(byte[] cells, Random random, boolean mycelium, boolean legacy) {
        fill(cells, random, 0, 0, 0, WIDTH, HEIGHT, WIDTH, 0.5F);
        if (!legacy) {
            if (random.nextBoolean()) corner(cells, random, 0.51F);
            if (random.nextBoolean()) corner(cells, random, 0.49F);
        }
        if (mycelium) {
            if (random.nextBoolean()) limitHeight(cells, random, true);
            lowerHalf(cells, random);
        } else {
            if (random.nextBoolean()) corner(cells, random, 0.48F);
            if (random.nextInt(5) != 0) {
                limitHeight(cells, random, random.nextBoolean());
            } else if (random.nextBoolean()) {
                lowerHalf(cells, random);
            }
        }
    }

    private static void lowerHalf(byte[] cells, Random random) {
        fill(cells, random, 0, 0, 0, WIDTH, HEIGHT / 2, WIDTH, 0.51F + 0.01F * random.nextFloat());
    }

    private static void limitHeight(byte[] cells, Random random, boolean ceiling) {
        int thickness = random.nextInt(25);
        fill(cells, random, 0, ceiling ? HEIGHT - thickness : 0, 0, WIDTH, thickness, WIDTH, 0.47F);
    }

    private static void corner(byte[] cells, Random random, float probability) {
        int sx, sy, sz;
        do {
            sx = 1 + random.nextInt(WIDTH);
            sy = 1 + random.nextInt(HEIGHT);
            sz = 1 + random.nextInt(WIDTH);
        } while (sx * sy * sz > VOLUME / 2);
        int x = random.nextBoolean() ? 0 : WIDTH - sx;
        int y = random.nextBoolean() ? 0 : HEIGHT - sy;
        int z = random.nextBoolean() ? 0 : WIDTH - sz;
        fill(cells, random, x, y, z, sx, sy, sz, probability);
    }

    private static void fill(byte[] cells, Random random, int x, int y, int z, int sx, int sy, int sz, float chance) {
        for (int j = y; j < y + sy; j++) {
            for (int k = z; k < z + sz; k++) {
                int start = index(x, j, k);
                for (int pos = start; pos < start + sx; pos++) {
                    cells[pos] = (byte) (random.nextFloat() < chance ? 0 : 1);
                }
            }
        }
    }

    // Roll three 3x3 planes along X. This counts all 27 cells, including the center, on the old snapshot.
    static void smooth(byte[] cells, byte[] scratch, int rounds) {
        for (int round = 0; round < rounds; round++) {
            System.arraycopy(cells, 0, scratch, 0, VOLUME);
            for (int y = 1; y < HEIGHT - 1; y++) {
                for (int z = 1; z < WIDTH - 1; z++) {
                    int start = index(0, y, z);
                    int left = plane(scratch, start);
                    int middle = plane(scratch, start + 1);
                    for (int pos = start + 1; pos < start + WIDTH - 1; pos++) {
                        int right = plane(scratch, pos + 1);
                        cells[pos] = (byte) (left + middle + right < 14 ? 0 : 1);
                        left = middle;
                        middle = right;
                    }
                }
            }
        }
    }

    private static int plane(byte[] source, int pos) {
        return row(source, pos - LAYER) + row(source, pos) + row(source, pos + LAYER);
    }

    private static int row(byte[] source, int pos) {
        return source[pos - WIDTH] + source[pos] + source[pos + WIDTH];
    }

    // Seal air on an outer face if the very next cell into the volume is already a wall.
    private static void closePits(byte[] cells) {
        for (int i = 0; i < WIDTH; i++) {
            for (int j = 0; j < WIDTH; j++) {
                cells[index(i, 0, j)] |= cells[index(i, 1, j)];
                cells[index(i, HEIGHT - 1, j)] |= cells[index(i, HEIGHT - 2, j)];
            }
            for (int y = 0; y < HEIGHT; y++) {
                cells[index(i, y, 0)] |= cells[index(i, y, 1)];
                cells[index(i, y, WIDTH - 1)] |= cells[index(i, y, WIDTH - 2)];
                cells[index(0, y, i)] |= cells[index(1, y, i)];
                cells[index(WIDTH - 1, y, i)] |= cells[index(WIDTH - 2, y, i)];
            }
        }
    }
}
