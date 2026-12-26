package com.github.limingzxc.mitenewera.item.repair;

import java.util.Optional;

import com.github.limingzxc.mitenewera.item.repair.AnvilDurabilityRules.Inspection;
import com.github.limingzxc.mitenewera.item.repair.AnvilDurabilityRules.Status;
import com.github.limingzxc.mitenewera.item.repair.RepairQuoteRules.Quote;

/** E04-06. Compute a candidate next state. Only a successful material claim may publish it. */
final class AnvilToolRepairWear {

    private AnvilToolRepairWear() {}

    /**
     * The tool category supplies its own explicit ratio. No default or rounding rule is known.
     * Refuse fractional wear until the category's rounding policy is specified.
     */
    static Optional<Inspection> plan(int damage, int metalFactor, Quote quote, int numerator, int denominator) {
        Inspection current = AnvilDurabilityRules.inspect(damage, metalFactor);
        if (current.getStatus() != Status.READY || current.isDestroyed()
            || quote == null
            || !quote.canStart()
            || quote.getTarget()
                .isChainmail()
            || quote.getTarget()
                .getMaterialDurabilityFactor() > metalFactor
            || numerator <= 0
            || denominator <= 0) {
            return Optional.empty();
        }

        long scaled = (long) quote.getRestoredDamage() * numerator;
        if (scaled % denominator != 0) return Optional.empty();
        long total = damage + scaled / denominator;
        int next = (int) Math.min(total, current.getCapacity());
        return Optional.of(AnvilDurabilityRules.inspect(next, metalFactor));
    }
}
