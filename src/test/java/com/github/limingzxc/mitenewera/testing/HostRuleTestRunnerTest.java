package com.github.limingzxc.mitenewera.testing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import org.junit.Test;

public class HostRuleTestRunnerTest {

    @Test
    public void reportsEachCheckByStableIdAndContainsAssertionFailures() {
        HostRuleTestRunner.register(new HostRuleCheck() {

            @Override
            public String id() {
                return "A04-01-pass";
            }

            @Override
            public void verify(HostTestContext context) {}
        });
        HostRuleTestRunner.register(new HostRuleCheck() {

            @Override
            public String id() {
                return "A04-01-fail";
            }

            @Override
            public void verify(HostTestContext context) {
                fail("expected fixture failure");
            }
        });

        HostRuleTestRunner.Report report = HostRuleTestRunner.run(null);
        Map<String, HostRuleTestRunner.Result> byId = new HashMap<>();
        for (HostRuleTestRunner.Result result : report.getResults()) {
            byId.put(result.getId(), result);
        }

        assertTrue(
            byId.get("A04-01-pass")
                .isPassed());
        assertFalse(
            byId.get("A04-01-fail")
                .isPassed());
        assertEquals(1, report.getPassed());
        assertEquals(1, report.getFailed());
    }

    @Test
    public void rejectsDuplicateIdsInsteadOfSilentlyReplacingFixtures() {
        String id = "A04-01-duplicate";
        HostRuleTestRunner.register(noOp(id));

        try {
            HostRuleTestRunner.register(noOp(id));
            fail("duplicate host check should be rejected");
        } catch (IllegalStateException expected) {
            assertTrue(
                expected.getMessage()
                    .contains(id));
        }
    }

    @Test
    public void recordsLinkageFailureAndContinuesWithTheNextIsolatedCheck() {
        final NoSuchMethodError missingMethod = new NoSuchMethodError("client-only constructor removed by Forge");
        HostRuleCheck broken = new HostRuleCheck() {

            @Override
            public String id() {
                return "A04-linkage-failure";
            }

            @Override
            public void verify(HostTestContext context) {
                throw missingMethod;
            }
        };
        HostRuleTestRunner.Report report = HostRuleTestRunner
            .runChecks(Arrays.asList(broken, noOp("A04-after-linkage")), null);

        assertEquals(2, report.getTotal());
        assertEquals(1, report.getFailed());
        assertEquals(1, report.getPassed());
        org.junit.Assert.assertSame(
            missingMethod,
            report.getResults()
                .get(0)
                .getFailure());
        assertTrue(
            report.getResults()
                .get(1)
                .isPassed());
        assertEquals(
            "A04-after-linkage",
            report.getResults()
                .get(1)
                .getId());
    }

    @Test
    public void doesNotSwallowVirtualMachineErrors() {
        final VirtualMachineError fatal = new VirtualMachineError("fatal fixture error") {};
        HostRuleCheck broken = new HostRuleCheck() {

            @Override
            public String id() {
                return "A04-fatal-vm-error";
            }

            @Override
            public void verify(HostTestContext context) {
                throw fatal;
            }
        };
        try {
            HostRuleTestRunner.runChecks(Collections.singletonList(broken), null);
            fail("VM errors must escape the per-check failure collector");
        } catch (VirtualMachineError actual) {
            org.junit.Assert.assertSame(fatal, actual);
        }
    }

    private static HostRuleCheck noOp(final String id) {
        return new HostRuleCheck() {

            @Override
            public String id() {
                return id;
            }

            @Override
            public void verify(HostTestContext context) {}
        };
    }
}
