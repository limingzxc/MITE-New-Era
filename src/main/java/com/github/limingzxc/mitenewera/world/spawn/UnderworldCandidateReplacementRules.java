package com.github.limingzxc.mitenewera.world.spawn;

import java.util.function.IntUnaryOperator;

/** WORLD-010: one replacement check after the caller selects an underworld candidate. */
public final class UnderworldCandidateReplacementRules {

    private static final int TICKET_COUNT = 6;

    private UnderworldCandidateReplacementRules() {}

    /**
     * Provisional IDs and ticket convention. The caller supplies a uniform draw below the exclusive bound.
     * Only the two original candidates draw a ticket, and only zero replaces them.
     */
    public static String replace(String candidate, IntUnaryOperator draw) {
        String replacement;
        switch (candidate) {
            case "VampireBat":
                replacement = "GiantVampireBat";
                break;
            case "Longdead":
                replacement = "Guard";
                break;
            default:
                return candidate;
        }

        int ticket = draw.applyAsInt(TICKET_COUNT);
        if (ticket < 0 || ticket >= TICKET_COUNT) {
            throw new IllegalArgumentException("Invalid underworld replacement ticket: " + ticket);
        }
        return ticket == 0 ? replacement : candidate;
    }
}
