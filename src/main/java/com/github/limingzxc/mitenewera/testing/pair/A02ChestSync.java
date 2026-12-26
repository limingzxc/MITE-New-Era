package com.github.limingzxc.mitenewera.testing.pair;

import java.util.function.IntPredicate;

/** Wait only for the known pre-update state of the live A02 chest. */
final class A02ChestSync {

    static final int MAX_WAIT_TICKS = 40;
    private int waited;

    boolean ready(int index, boolean empty, IntPredicate matches, boolean extraStack) {
        if (extraStack) throw new AssertionError("Unexpected A02 inventory or cursor stack before sample " + index);
        if (!empty && matches.test(index)) {
            waited = 0;
            return true;
        }
        boolean pending = index == 0 ? empty : !empty && matches.test(index - 1);
        if (!pending) throw new AssertionError("Wrong A02 chest stack before sample " + index);
        if (++waited > MAX_WAIT_TICKS) {
            throw new AssertionError(
                "A02 chest sample " + index + " not synchronized after " + MAX_WAIT_TICKS + " ticks");
        }
        return false;
    }
}
