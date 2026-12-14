package com.github.limingzxc.mitenewera.item.enchant;

import com.github.limingzxc.mitenewera.item.enchant.EnchantPaymentRules.Branch;
import com.github.limingzxc.mitenewera.item.enchant.EnchantPaymentRules.Decision;

/** Standalone G02-05 review fixture. No game or JUnit runtime is required. */
public final class EnchantPaymentFixture {

    private EnchantPaymentFixture() {}

    public static void main(String[] args) {
        if (args.length != 4 || !("true".equals(args[2]) || "false".equals(args[2]))) {
            throw new IllegalArgumentException("Expected: quote rawXp true|false branch");
        }
        Decision decision = EnchantPaymentRules.decide(
            Integer.parseInt(args[0]),
            Integer.parseInt(args[1]),
            Boolean.parseBoolean(args[2]),
            Branch.valueOf(args[3]));
        System.out.printf(
            "cost=%d outcome=%s requestedRawXpDelta=%d%n",
            decision.getRawXpCost(),
            decision.getOutcome(),
            decision.getRequestedRawXpDelta());
    }
}
