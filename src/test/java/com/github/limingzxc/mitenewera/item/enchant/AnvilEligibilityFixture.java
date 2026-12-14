package com.github.limingzxc.mitenewera.item.enchant;

import com.github.limingzxc.mitenewera.item.enchant.AnvilEligibilityRules.SecondItem;
import com.github.limingzxc.mitenewera.item.enchant.AnvilEligibilityRules.Target;

/** Standalone review table for G02-07, including empty slots. */
public final class AnvilEligibilityFixture {

    private AnvilEligibilityFixture() {}

    public static void main(String[] args) {
        System.out.println("enchantable\tenchanted\tsecond\tbookApplies=false\tbookApplies=true");
        printRows("empty\t-", null);
        for (boolean enchantable : new boolean[] { false, true }) {
            for (boolean enchanted : new boolean[] { false, true }) {
                printRows(enchantable + "\t" + enchanted, new Target(enchantable, enchanted));
            }
        }
    }

    private static void printRows(String facts, Target target) {
        printRow(facts, target, null);
        for (SecondItem second : SecondItem.values()) {
            printRow(facts, target, second);
        }
    }

    private static void printRow(String facts, Target target, SecondItem second) {
        System.out.printf(
            "%s\t%s\t%s\t%s%n",
            facts,
            second == null ? "empty" : second,
            AnvilEligibilityRules.select(target, second, false),
            AnvilEligibilityRules.select(target, second, true));
    }
}
