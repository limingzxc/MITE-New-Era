package com.github.limingzxc.mitenewera.testing.pair;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;

import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;

/** B07-03. Covered pools in one chunk. Only the two server-side biome columns differ. */
final class ColdWaterPair {

    private static final int STOCK = 100000;
    private static final float START = 3.95f;

    private ColdWaterPair() {}

    static void fill(World world, int y) {
        for (int x : new int[] { 7, 9 }) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (Math.abs(dx) + Math.abs(dz) == 1) world.setBlock(x + dx, y, 8 + dz, Blocks.stone);
                }
            }
            world.getChunkFromBlockCoords(x, 8)
                .getBiomeArray()[8 * 16 + x] = (byte) (x == 7 ? BiomeGenBase.taiga : BiomeGenBase.plains).biomeID;
            if (!world.setBlock(x, y, 8, Blocks.water)) throw new AssertionError("Pool not filled");
        }
    }

    static void seed(PlayerState state, boolean a) {
        state.setLongTermNutrition(STOCK, STOCK, STOCK);
        state.setFoodState(a ? 5 : 4, a ? 4 : 5, START, 0, 0, 0);
    }

    static boolean ready(EntityPlayer player, boolean a) {
        PlayerState state = PlayerStateModule.get(player);
        return state != null && state.getProtein() <= STOCK
            && state.getProtein() > STOCK - 1200
            && state.getNutrition() == (a ? 4 : 5);
    }

    /** Count updates from the same snapshot, independent of network delay and UI frame rate. */
    static int check(EntityPlayer player, boolean a) {
        PlayerState state = PlayerStateModule.get(player);
        if (!ready(player, a) || state.getOwner() != player
            || player.dimension != 0
            || !player.isEntityAlive()
            || !(a ? "MNEA" : "MNEB").equals(player.getCommandSenderName())) {
            throw new AssertionError("Player or stocks changed " + PairState.describe(player));
        }
        int updates = STOCK - state.getProtein();
        if (!matches(state, a, updates))
            throw new AssertionError("Unexpected wet metabolism " + PairState.describe(player));
        return updates;
    }

    static int exchangeAt(boolean a) {
        return a ? 17 : 20;
    }

    private static boolean matches(PlayerState state, boolean a, int updates) {
        int exchange = updates >= exchangeAt(a) ? 1 : 0;
        float hunger = START + updates * (a ? .003f : .0025f) - 4 * exchange;
        return state.getSatiation() == (a ? 5 : 4) - exchange && state.getNutrition() == (a ? 4 : 5)
            && state.getEssentialFat() == STOCK - updates
            && state.getPhytonutrients() == STOCK - updates
            && Math.abs(state.getHunger() - hunger) < .0001f
            && Math.abs(state.getNutritionOnlyHunger() - updates * .0005f) < .0001f;
    }
}
