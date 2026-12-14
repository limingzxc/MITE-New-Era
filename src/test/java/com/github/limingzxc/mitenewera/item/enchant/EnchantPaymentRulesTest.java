package com.github.limingzxc.mitenewera.item.enchant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

import com.github.limingzxc.mitenewera.item.enchant.EnchantPaymentRules.Branch;
import com.github.limingzxc.mitenewera.item.enchant.EnchantPaymentRules.Decision;
import com.github.limingzxc.mitenewera.item.enchant.EnchantPaymentRules.Outcome;

public class EnchantPaymentRulesTest {

    @Test
    public void ordinaryPaymentUsesOneHundredRawXpPerQuotedPoint() {
        check(1, 100, false, Branch.ORDINARY_NONEMPTY, 100, Outcome.ENCHANT_ITEM, -100);
        check(100, 10000, false, Branch.ORDINARY_NONEMPTY, 10000, Outcome.ENCHANT_ITEM, -10000);
    }

    @Test
    public void ordinaryPaymentAcceptsExactBalanceAndOnlyRequestsTheCost() {
        check(7, 699, false, Branch.ORDINARY_NONEMPTY, 700, Outcome.INSUFFICIENT_RAW_XP, 0);
        check(7, 700, false, Branch.ORDINARY_NONEMPTY, 700, Outcome.ENCHANT_ITEM, -700);
        check(7, 701, false, Branch.ORDINARY_NONEMPTY, 700, Outcome.ENCHANT_ITEM, -700);
    }

    @Test
    public void creativeStillRequestsTheEntireCostEvenInDebt() {
        check(7, 0, true, Branch.ORDINARY_NONEMPTY, 700, Outcome.ENCHANT_ITEM, -700);
        check(7, -800, true, Branch.ORDINARY_NONEMPTY, 700, Outcome.ENCHANT_ITEM, -700);
        check(7, -800, false, Branch.ORDINARY_NONEMPTY, 700, Outcome.INSUFFICIENT_RAW_XP, 0);
    }

    @Test
    public void emptyOrdinaryRollNeverRequestsXpEvenInCreative() {
        check(7, 700, false, Branch.ORDINARY_EMPTY, 700, Outcome.NO_ENCHANTMENTS, 0);
        check(7, 0, true, Branch.ORDINARY_EMPTY, 700, Outcome.NO_ENCHANTMENTS, 0);
    }

    @Test
    public void insufficientBalanceTakesPrecedenceOverAnEmptyRoll() {
        check(7, 699, false, Branch.ORDINARY_EMPTY, 700, Outcome.INSUFFICIENT_RAW_XP, 0);
    }

    @Test
    public void waterBottleRequiresPaymentAndYieldsAnExperienceBottleBranch() {
        check(2, 199, false, Branch.WATER_BOTTLE, 200, Outcome.INSUFFICIENT_RAW_XP, 0);
        check(2, 200, false, Branch.WATER_BOTTLE, 200, Outcome.EXPERIENCE_BOTTLE, -200);
        check(2, 0, true, Branch.WATER_BOTTLE, 200, Outcome.EXPERIENCE_BOTTLE, -200);
    }

    @Test
    public void normalGoldenAppleRequiresPaymentAndYieldsAnEnchantedAppleBranch() {
        check(2, 199, false, Branch.NORMAL_GOLDEN_APPLE, 200, Outcome.INSUFFICIENT_RAW_XP, 0);
        check(2, 200, false, Branch.NORMAL_GOLDEN_APPLE, 200, Outcome.ENCHANTED_GOLDEN_APPLE, -200);
        check(2, 0, true, Branch.NORMAL_GOLDEN_APPLE, 200, Outcome.ENCHANTED_GOLDEN_APPLE, -200);
    }

    @Test
    public void nonpositiveQuotesCannotRequestFreePaymentOrCredit() {
        assertThrows(IllegalArgumentException.class, () -> EnchantPaymentRules.decide(0, 0, true, Branch.WATER_BOTTLE));
        assertThrows(
            IllegalArgumentException.class,
            () -> EnchantPaymentRules.decide(-1, 0, false, Branch.ORDINARY_NONEMPTY));
    }

    @Test
    public void missingBranchIsNotTreatedAsAValidRoll() {
        assertThrows(IllegalArgumentException.class, () -> EnchantPaymentRules.decide(7, 700, false, null));
    }

    @Test
    public void costCannotWrapIntoAReward() {
        assertThrows(
            ArithmeticException.class,
            () -> EnchantPaymentRules.decide(Integer.MAX_VALUE / 100 + 1, 0, true, Branch.ORDINARY_NONEMPTY));
    }

    private static void check(int quote, int rawXp, boolean creative, Branch branch, int cost, Outcome outcome,
        int requestedDelta) {
        Decision decision = EnchantPaymentRules.decide(quote, rawXp, creative, branch);
        assertEquals("raw XP cost", cost, decision.getRawXpCost());
        assertEquals("outcome", outcome, decision.getOutcome());
        assertEquals("raw XP request", requestedDelta, decision.getRequestedRawXpDelta());
    }
}
