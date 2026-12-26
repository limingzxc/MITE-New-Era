package com.github.limingzxc.mitenewera.testing.pair;

/** Record the first successful snapshot and the following two retry intervals on the client thread. */
final class RetryObservation {

    private int ticks;
    private int requests;
    private int lastRequest;
    private int appliedAt;
    private Object target;
    private long generation;
    private boolean completed;

    void tick(Object player, long requested) {
        if (completed) return;
        ++ticks;
        if (appliedAt != 0 && (player != target || requested != 0)) {
            throw new AssertionError("New target or snapshot request during the post-apply interval");
        }
        if (requested == 0) return;
        if (generation != 0 && (player != target || requested != generation || ticks - lastRequest != 20)) {
            throw new AssertionError("Unexpected retry target, generation or tick");
        }
        target = player;
        generation = requested;
        requests++;
        lastRequest = ticks;
    }

    void applied(Object player, long accepted) {
        if (completed) return;
        if (player != target || generation != accepted || requests == 0) {
            throw new AssertionError("Applied snapshot without a matching request");
        }
        if (appliedAt == 0) appliedAt = ticks;
    }

    String evidence() {
        if (appliedAt == 0 || ticks - appliedAt < 41) return null;
        if (requests < 2) throw new AssertionError("First request did not require a retry");
        completed = true;
        target = null;
        return "generation=" + generation
            + " requests="
            + requests
            + " lastRequest="
            + lastRequest
            + " appliedAt="
            + appliedAt
            + " observedTicks="
            + (ticks - appliedAt)
            + " postApplyRequests=0";
    }
}
