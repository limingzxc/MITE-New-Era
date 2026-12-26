package com.github.limingzxc.mitenewera.testing;

import java.io.IOException;
import java.nio.file.Paths;

import net.minecraft.server.MinecraftServer;

import com.github.limingzxc.mitenewera.MiteNewEra;
import com.github.limingzxc.mitenewera.world.gen.OverworldHostCheck;

/** Explicit opt-in for a disposable dedicated-server fixture; no gameplay defaults are changed. */
public final class HostTestAutomation {

    private HostTestAutomation() {}

    public static void runIfEnabled() {
        if (!Boolean.getBoolean("mitenewera.runHostTests")) return;
        if (!Boolean.getBoolean("mitenewera.enableHostTests")) {
            throw new IllegalStateException("Automated host checks require enableHostTests=true");
        }
        MinecraftServer server = MinecraftServer.getServer();
        try {
            HostTestContext context = new HostTestContext(server, server.worldServerForDimension(0), null);
            HostRuleTestRunner.Report report = Boolean.getBoolean("mitenewera.generationTests")
                ? HostRuleTestRunner.runChecks(OverworldHostCheck.checks(), context)
                : HostRuleTestRunner.run(context);
            HostTestReportWriter
                .write(Paths.get(System.getProperty("mitenewera.hostTestReport", "host-test-results.xml")), report);
            for (HostRuleTestRunner.Result result : report.getResults()) {
                MiteNewEra.LOG.info("MNE host check {}: {}", result.getId(), result.isPassed() ? "PASS" : "FAIL");
                if (!result.isPassed()) MiteNewEra.LOG.error("Host assertion failed", result.getFailure());
            }
            MiteNewEra.LOG.info("MNE host tests: {}/{} passed", report.getPassed(), report.getTotal());
        } catch (IOException failure) {
            throw new IllegalStateException("Could not preserve host-test evidence", failure);
        } finally {
            // The Gradle wrapper validates the report, including missing/zero/failed checks.
            server.initiateShutdown();
        }
    }
}
