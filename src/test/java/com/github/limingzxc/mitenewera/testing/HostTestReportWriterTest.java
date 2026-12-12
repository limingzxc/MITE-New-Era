package com.github.limingzxc.mitenewera.testing;

import static org.junit.Assert.assertEquals;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.Test;
import org.w3c.dom.Element;

public class HostTestReportWriterTest {

    @Test
    public void zeroChecksProducesAFailingReportInsteadOfFalseSuccess() throws Exception {
        Element suite = parse(HostTestReportWriter.toXml(HostRuleTestRunner.runChecks(Collections.emptyList(), null)));
        assertEquals("1", suite.getAttribute("tests"));
        assertEquals("1", suite.getAttribute("failures"));
    }

    @Test
    public void reportsRealFailuresAndEscapesDiagnosticText() throws Exception {
        HostRuleCheck passing = check("A04-pass", false);
        HostRuleCheck failing = check("A04-<reject>&\"", true);
        Element suite = parse(
            HostTestReportWriter.toXml(HostRuleTestRunner.runChecks(Arrays.asList(passing, failing), null)));
        assertEquals("2", suite.getAttribute("tests"));
        assertEquals("1", suite.getAttribute("failures"));
        assertEquals("0", suite.getAttribute("skipped"));
        assertEquals(
            "A04-<reject>&\"",
            ((Element) suite.getElementsByTagName("testcase")
                .item(1)).getAttribute("name"));
        assertEquals(
            "java.lang.AssertionError: <expected>&\"",
            ((Element) suite.getElementsByTagName("failure")
                .item(0)).getAttribute("message"));
    }

    private static HostRuleCheck check(final String id, final boolean fail) {
        return new HostRuleCheck() {

            @Override
            public String id() {
                return id;
            }

            @Override
            public void verify(HostTestContext context) {
                if (fail) throw new AssertionError("<expected>&\"");
            }
        };
    }

    private static Element parse(String xml) throws Exception {
        return DocumentBuilderFactory.newInstance()
            .newDocumentBuilder()
            .parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)))
            .getDocumentElement();
    }
}
