package com.github.limingzxc.mitenewera.crafting;

import java.util.Objects;

import com.github.limingzxc.mitenewera.crafting.CraftingQuoteRules.Quote;
import com.github.limingzxc.mitenewera.crafting.CraftingQuoteRules.Terms;
import com.github.limingzxc.mitenewera.crafting.OrderedCraftingRules.Grid;

/**
 * Independent CRAFT-002 session transitions. A single server owner must retain the returned current
 * state and deduplicate tick delivery. Neither a completion intent nor its acknowledgment changes
 * inventory or XP; old immutable snapshots cannot enforce a host transaction's exactly-once commit.
 */
public final class CraftingSessionRules {

    private CraftingSessionRules() {}

    public enum Status {
        READY,
        RUNNING,
        PAUSED,
        AWAITING_INPUT,
        FINISHABLE,
        COMPLETED,
        RESET
    }

    public enum ResetReason {
        NONE,
        QUOTE_REJECTED,
        CONTAINER_CLOSED,
        CANCELLED,
        ACTION_INVALID,
        STALE_INPUT,
        RESULT_CHANGED,
        TERMS_CHANGED
    }

    public enum CompletionStatus {
        READY,
        INCOMPLETE,
        STALE_SESSION,
        STALE_INPUT,
        REVALIDATION_FAILED,
        REPLAYED_REQUEST
    }

    /**
     * These are server-adapter facts. resultKey must encode variant/tag equivalence not represented
     * by the static D01 output. It is not a client-provided authorization token. Each observation
     * recomputes the first structural match and all implemented D01 eligibility conditions.
     */
    public static Observation observe(OrderedCraftingRules rules, Grid grid, CraftingQuoteRules.Context context,
        Integer selectedQuality, String resultKey, long inputVersion) {
        if (rules == null || resultKey == null
            || resultKey.trim()
                .isEmpty()
            || inputVersion < 0) {
            throw new IllegalArgumentException("Rules, resolved result key and nonnegative input version are required");
        }
        return new Observation(rules.quote(grid, context, selectedQuality), selectedQuality, resultKey, inputVersion);
    }

    public static State select(Observation observation) {
        required(observation);
        boolean ready = observation.quote.canStart();
        return new State(
            observation,
            ready ? Status.READY : Status.RESET,
            0,
            0,
            -1,
            false,
            ready ? ResetReason.NONE : ResetReason.QUOTE_REJECTED);
    }

    public static State start(State state, boolean continueWhenFree) {
        required(state);
        if (state.status != Status.READY) throw new IllegalArgumentException("Only a ready session can start");
        return new State(
            state.observation,
            Status.RUNNING,
            0,
            nextRevision(state),
            state.lastCommittedRequestId,
            continueWhenFree,
            ResetReason.NONE);
    }

    public static State cancel(State state) {
        required(state);
        if (state.status == Status.RESET || state.status == Status.COMPLETED) return state;
        return new State(
            state.observation,
            Status.RESET,
            0,
            nextRevision(state),
            state.lastCommittedRequestId,
            false,
            ResetReason.CANCELLED);
    }

    /** Exactly one already-deduplicated authoritative tick. Terminal states never restart themselves. */
    public static State tick(State state, Observation current, boolean craftingProceed, boolean containerOpen,
        boolean actionValid) {
        required(state);
        required(current);
        if (state.status == Status.RESET || state.status == Status.COMPLETED) return state;
        ResetReason reset = !containerOpen ? ResetReason.CONTAINER_CLOSED
            : !actionValid ? ResetReason.ACTION_INVALID : revalidation(state, current);
        if (reset != ResetReason.NONE) {
            return new State(current, Status.RESET, 0, nextRevision(state), state.lastCommittedRequestId, false, reset);
        }
        if (state.status == Status.READY || state.status == Status.FINISHABLE) {
            return new State(
                current,
                state.status,
                state.elapsedTicks,
                nextRevision(state),
                state.lastCommittedRequestId,
                state.continueWhenFree,
                ResetReason.NONE);
        }
        // A successful craft consumed inputs externally. The next cycle needs the owner's newer
        // post-commit input revision; reusing the pre-consumption observation must not accrue time.
        if (state.status == Status.AWAITING_INPUT && current.inputVersion == state.observation.inputVersion) {
            return new State(
                current,
                Status.AWAITING_INPUT,
                0,
                nextRevision(state),
                state.lastCommittedRequestId,
                state.continueWhenFree,
                ResetReason.NONE);
        }
        boolean advance = CraftingQuoteRules.mayAdvance(craftingProceed, current.quote.canAdvance());
        int ticks = state.elapsedTicks + (advance ? 1 : 0);
        Status status = ticks >= current.quote.getTerms()
            .getPeriodTicks() ? Status.FINISHABLE : advance ? Status.RUNNING : Status.PAUSED;
        return new State(
            current,
            status,
            ticks,
            nextRevision(state),
            state.lastCommittedRequestId,
            state.continueWhenFree,
            ResetReason.NONE);
    }

    /**
     * Requotes at completion. Rejected plans expose no terms. expectedRevision/inputVersion and the
     * monotonic requestId come from the serialized server owner, never directly from a client claim.
     */
    public static CompletionIntent planCompletion(State state, Observation current, long expectedRevision,
        long expectedInputVersion, long requestId, boolean containerOpen, boolean actionValid) {
        required(state);
        required(current);
        if (expectedRevision < 0 || expectedInputVersion < 0 || requestId < 0) {
            throw new IllegalArgumentException("Versions and request ID must be nonnegative");
        }
        CompletionStatus status;
        if (requestId <= state.lastCommittedRequestId) status = CompletionStatus.REPLAYED_REQUEST;
        else if (expectedRevision != state.revision) status = CompletionStatus.STALE_SESSION;
        else if (expectedInputVersion != current.inputVersion || current.inputVersion < state.observation.inputVersion)
            status = CompletionStatus.STALE_INPUT;
        else if (state.status != Status.FINISHABLE) status = CompletionStatus.INCOMPLETE;
        else if (!containerOpen || !actionValid || revalidation(state, current) != ResetReason.NONE)
            status = CompletionStatus.REVALIDATION_FAILED;
        else status = CompletionStatus.READY;
        return new CompletionIntent(state, current, requestId, status);
    }

    /**
     * Call only after the external owner knows whether its inventory/XP transaction committed. A
     * failed transaction keeps this state unchanged. An intent is valid only for its exact source
     * snapshot; the owner must replace that snapshot with this returned state before another request.
     */
    public static State acknowledgeCompletion(State state, CompletionIntent intent, boolean transactionCommitted) {
        required(state);
        if (intent == null || intent.source != state || !intent.isReady()) {
            throw new IllegalArgumentException("A ready intent for this exact current state is required");
        }
        if (!transactionCommitted) return state;
        boolean continues = state.continueWhenFree && intent.current.quote.getTerms()
            .getXpCost() == 0;
        return new State(
            intent.current,
            continues ? Status.AWAITING_INPUT : Status.COMPLETED,
            0,
            nextRevision(state),
            intent.requestId,
            continues,
            ResetReason.NONE);
    }

    private static ResetReason revalidation(State state, Observation current) {
        if (current.inputVersion < state.observation.inputVersion) return ResetReason.STALE_INPUT;
        if (!current.quote.canStart()) return ResetReason.QUOTE_REJECTED;
        Observation previous = state.observation;
        if (!previous.resultKey.equals(current.resultKey)
            || !Objects.equals(previous.selectedQuality, current.selectedQuality)
            || !previous.quote.getMatch()
                .getRecipe()
                .getOutputId()
                .equals(
                    current.quote.getMatch()
                        .getRecipe()
                        .getOutputId())
            || previous.quote.getMatch()
                .getRecipe()
                .getOutputCount()
                != current.quote.getMatch()
                    .getRecipe()
                    .getOutputCount())
            return ResetReason.RESULT_CHANGED;
        Terms before = previous.quote.getTerms();
        Terms after = current.quote.getTerms();
        // Conservatively reset changed terms; this is a project policy, not a legacy-equivalence claim.
        if (before.getPeriodTicks() != after.getPeriodTicks() || before.getXpCost() != after.getXpCost())
            return ResetReason.TERMS_CHANGED;
        return ResetReason.NONE;
    }

    private static long nextRevision(State state) {
        return Math.incrementExact(state.revision);
    }

    private static void required(Object value) {
        if (value == null) throw new IllegalArgumentException("Session input is required");
    }

    public static final class Observation {

        private final Quote quote;
        private final Integer selectedQuality;
        private final String resultKey;
        private final long inputVersion;

        private Observation(Quote quote, Integer selectedQuality, String resultKey, long inputVersion) {
            this.quote = quote;
            this.selectedQuality = selectedQuality;
            this.resultKey = resultKey;
            this.inputVersion = inputVersion;
        }

        public Quote getQuote() {
            return quote;
        }

        public long getInputVersion() {
            return inputVersion;
        }
    }

    public static final class State {

        private final Observation observation;
        private final Status status;
        private final int elapsedTicks;
        private final long revision;
        private final long lastCommittedRequestId;
        private final boolean continueWhenFree;
        private final ResetReason resetReason;

        private State(Observation observation, Status status, int elapsedTicks, long revision,
            long lastCommittedRequestId, boolean continueWhenFree, ResetReason resetReason) {
            this.observation = observation;
            this.status = status;
            this.elapsedTicks = elapsedTicks;
            this.revision = revision;
            this.lastCommittedRequestId = lastCommittedRequestId;
            this.continueWhenFree = continueWhenFree;
            this.resetReason = resetReason;
        }

        public Status getStatus() {
            return status;
        }

        public int getElapsedTicks() {
            return elapsedTicks;
        }

        public long getRevision() {
            return revision;
        }

        public long getInputVersion() {
            return observation.inputVersion;
        }

        public long getLastCommittedRequestId() {
            return lastCommittedRequestId;
        }

        public boolean continuesWhenFree() {
            return continueWhenFree;
        }

        public ResetReason getResetReason() {
            return resetReason;
        }
    }

    public static final class CompletionIntent {

        private final State source;
        private final Observation current;
        private final long requestId;
        private final CompletionStatus status;

        private CompletionIntent(State source, Observation current, long requestId, CompletionStatus status) {
            this.source = source;
            this.current = current;
            this.requestId = requestId;
            this.status = status;
        }

        public CompletionStatus getStatus() {
            return status;
        }

        public boolean isReady() {
            return status == CompletionStatus.READY;
        }

        /** D01 terms are a quotation, not an input-consumption or inventory commit plan. */
        public Quote getQuote() {
            return isReady() ? current.quote : null;
        }

        public long getRequestId() {
            return requestId;
        }
    }
}
