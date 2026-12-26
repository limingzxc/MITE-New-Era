package com.github.limingzxc.mitenewera.testing.pair;

import net.minecraft.entity.item.EntityBoat;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.stats.StatList;

import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;

/** B06-08. Sample the rider input at each actual server boat update, independent of packet frequency. */
final class RowingPair extends EntityBoat {

    private final EntityPlayer rider;
    int forward;
    int reverse;
    int idle;
    float forwardInput;
    float reverseInput;
    private String mismatch;
    private final int beforeWalk;
    private int walked;
    int groundedTicks;

    RowingPair(EntityPlayerMP rider) {
        super(rider.worldObj, 7.5, 64, 10.5);
        this.rider = rider;
        beforeWalk = walkedCm(rider);
    }

    private static int walkedCm(EntityPlayerMP player) {
        return player.func_147099_x()
            .writeStat(StatList.distanceWalkedStat);
    }

    @Override
    public void onUpdate() {
        if (riddenByEntity != rider || rider.ridingEntity != this) {
            super.onUpdate();
            return;
        }
        float input = rider.moveForward;
        float before = PlayerStateModule.get(rider)
            .getHunger();
        super.onUpdate();
        float delta = PlayerStateModule.get(rider)
            .getHunger() - before;
        if (!(Math.abs(delta - Math.abs(input) * .01f) < .00001f)) {
            mismatch = "Boat update input=" + input + " hunger delta=" + delta;
        }
        if (input > 0) {
            forward++;
            forwardInput += input;
        } else if (input < 0) {
            reverse++;
            reverseInput -= input;
        }
        idle = input == 0 ? idle + 1 : 0;
    }

    static float cost(EntityPlayer player, boolean a) {
        if (!JumpSyncPairServer.seeded(player, a)) throw new AssertionError(PairState.describe(player));
        PlayerState state = PlayerStateModule.get(player);
        // Both players remain dry, with no healing or hunger exchange.
        return state.getHunger() - (a ? .5f : 1.5f) - (100000 - state.getProtein()) * .002f;
    }

    static void requireCost(EntityPlayer player, boolean a, float expected) {
        float extra = cost(player, a);
        if (!(Math.abs(extra - expected) < .001f)) {
            throw new AssertionError("Expected " + expected + " paid " + extra + " " + PairState.describe(player));
        }
    }

    String detail() {
        return "forward=" + forward
            + " reverse="
            + reverse
            + " idle="
            + idle
            + " forwardInput="
            + forwardInput
            + " reverseInput="
            + reverseInput
            + " cost="
            + expected()
            + " walkCm="
            + walked;
    }

    private float expected() {
        return (forwardInput + reverseInput) * .01f;
    }

    void check(EntityPlayerMP a, EntityPlayer b) {
        if (isDead || mismatch != null || b.isRiding()) throw new AssertionError(detail() + " " + mismatch);
        requireCost(b, false, 0);
        if (a == null) return;
        // Dismounting on solid ground can generate a short walk. Use the independent host statistic.
        int current = walkedCm(a) - beforeWalk;
        if (current < 0 || current > 150 || a.isSprinting() || (a.isRiding() && current != 0)) {
            throw new AssertionError("Unexpected walking while rowing " + current);
        }
        if (current != walked) groundedTicks = 0;
        walked = current;
        requireCost(a, true, expected() + walked * .0001f);
    }
}
