package com.github.limingzxc.mitenewera.testing.pair;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;

/** B05-03. Only the server sets the initial effect. Observe each phase independently of packet arrival. */
final class PoisonPair {

    private int previous;
    private boolean sawFirstBoundary;
    private boolean sawSecondBoundary;

    static void requireClear(EntityPlayer player) {
        if (player.getHealth() != 6 || player.isPotionActive(Potion.poison)) {
            throw new AssertionError("Expected a healthy player " + describe(player));
        }
    }

    static String describe(EntityPlayer player) {
        PotionEffect effect = player.getActivePotionEffect(Potion.poison);
        return player.getCommandSenderName() + " id="
            + player.getEntityId()
            + " health="
            + player.getHealth()
            + " poison="
            + (effect == null ? "none" : effect.getDuration() + "/" + effect.getAmplifier());
    }

    static boolean visible(EntityPlayer player, int health) {
        PotionEffect effect = player.getActivePotionEffect(Potion.poison);
        return effect != null && effect.getDuration() > 0
            && effect.getDuration() <= 301
            && effect.getAmplifier() == 0
            && player.getHealth() == health;
    }

    void start(EntityPlayer player) {
        player.addPotionEffect(new PotionEffect(Potion.poison.id, 301, 0));
        previous = 301;
        if (!visible(player, 6) || player.getActivePotionEffect(Potion.poison)
            .getDuration() != 301) {
            throw new AssertionError("Expected initial poison " + describe(player));
        }
    }

    // SURV-049/050: d300 still has six health, d299 five. After reconnect d200 has five, d199 four.
    void check(EntityPlayer player, boolean advanced) {
        PotionEffect effect = player.getActivePotionEffect(Potion.poison);
        if (effect == null) throw new AssertionError("Lost poison " + describe(player));
        int remaining = effect.getDuration();
        if (remaining != previous - (advanced ? 1 : 0) || remaining < 100 || !visible(player, 3 + remaining / 100)) {
            throw new AssertionError("Wrong poison phase after duration " + previous + " " + describe(player));
        }
        if (previous == 300 && remaining == 299) sawFirstBoundary = true;
        if (previous == 200 && remaining == 199) sawSecondBoundary = true;
        previous = remaining;
    }

    boolean firstHit() {
        return sawFirstBoundary && previous >= 200;
    }

    boolean secondHit() {
        return sawSecondBoundary;
    }
}
