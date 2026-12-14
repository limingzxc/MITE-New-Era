package com.github.limingzxc.mitenewera.item.enchanting;

import java.util.Optional;

import com.github.limingzxc.mitenewera.item.enchant.EnchantPaymentRules.Decision;
import com.github.limingzxc.mitenewera.player.progression.ProgressionRules;
import com.github.limingzxc.mitenewera.player.progression.ProgressionRules.ExperienceChange;

/** G02-13. One selection against a caller-owned balance. The projection already includes any requested debit. */
public final class EnchantmentProgression {

    private final Optional<Decision> payment;
    private final Optional<ExperienceChange> change;

    private EnchantmentProgression(Optional<Decision> payment, Optional<ExperienceChange> change) {
        this.payment = payment;
        this.change = change;
    }

    public static EnchantmentProgression projectNonCreative(EnchantmentCheckout checkout, int selectedTier, int rawXp,
        boolean hasEnchantments, float health, int satiation, int nutrition) {
        Optional<Decision> payment = checkout.decide(selectedTier, rawXp, false, hasEnchantments);
        Optional<ExperienceChange> change = payment.map(Decision::getRequestedRawXpDelta)
            .filter(delta -> delta < 0)
            .map(delta -> ProgressionRules.changeExperience(rawXp, delta, false, health, satiation, nutrition));
        return new EnchantmentProgression(payment, change);
    }

    /** A valid offer keeps its decision even when payment was refused. */
    public Optional<Decision> getPayment() {
        return payment;
    }

    public Optional<ExperienceChange> getChange() {
        return change;
    }
}
