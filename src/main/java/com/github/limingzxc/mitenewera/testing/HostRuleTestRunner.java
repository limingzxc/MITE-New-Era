package com.github.limingzxc.mitenewera.testing;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Registry and result collection for opt-in, in-game assertions. */
public final class HostRuleTestRunner {

    private static final Map<String, HostRuleCheck> CHECKS = new LinkedHashMap<>();

    private HostRuleTestRunner() {}

    public static synchronized void register(HostRuleCheck check) {
        if (check == null || check.id() == null
            || check.id()
                .trim()
                .isEmpty()) {
            throw new IllegalArgumentException("A host check must have a stable, non-empty id");
        }
        if (CHECKS.putIfAbsent(check.id(), check) != null) {
            throw new IllegalStateException("Duplicate host check id: " + check.id());
        }
    }

    public static synchronized List<HostRuleCheck> checks() {
        return Collections.unmodifiableList(new ArrayList<>(CHECKS.values()));
    }

    public static Report run(HostTestContext context) {
        return runChecks(checks(), context);
    }

    /** Runs an isolated collection, also allowing the report contract to be tested without global state. */
    public static Report runChecks(List<HostRuleCheck> checks, HostTestContext context) {
        List<Result> results = new ArrayList<>();
        for (HostRuleCheck check : checks) {
            try {
                check.verify(context);
                results.add(new Result(check.id(), null));
            } catch (Exception | AssertionError | LinkageError failure) {
                results.add(new Result(check.id(), failure));
            }
        }
        return new Report(results);
    }

    public static final class Report {

        private final List<Result> results;

        private Report(List<Result> results) {
            this.results = Collections.unmodifiableList(new ArrayList<>(results));
        }

        public int getTotal() {
            return results.size();
        }

        public int getPassed() {
            int passed = 0;
            for (Result result : results) {
                if (result.isPassed()) passed++;
            }
            return passed;
        }

        public int getFailed() {
            return getTotal() - getPassed();
        }

        public List<Result> getResults() {
            return results;
        }
    }

    public static final class Result {

        private final String id;
        private final Throwable failure;

        private Result(String id, Throwable failure) {
            this.id = id;
            this.failure = failure;
        }

        public String getId() {
            return id;
        }

        public boolean isPassed() {
            return failure == null;
        }

        public Throwable getFailure() {
            return failure;
        }
    }
}
