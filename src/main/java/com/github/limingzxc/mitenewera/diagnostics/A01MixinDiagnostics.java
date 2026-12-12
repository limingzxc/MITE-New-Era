package com.github.limingzxc.mitenewera.diagnostics;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Small, side-neutral diagnostic sink for loader and probe observations. */
public final class A01MixinDiagnostics {

    private static final Logger LOG = LogManager.getLogger("mitenewera-A01");
    private static final Set<String> OBSERVATIONS = new LinkedHashSet<>();

    private A01MixinDiagnostics() {}

    public static synchronized void record(String observation) {
        if (observation == null || observation.trim()
            .isEmpty()) {
            return;
        }
        if (OBSERVATIONS.add(observation)) {
            LOG.info("A01 mixin probe: {}", observation);
        }
    }

    public static synchronized Set<String> observations() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(OBSERVATIONS));
    }

    public static synchronized void clearForTest() {
        OBSERVATIONS.clear();
    }
}
