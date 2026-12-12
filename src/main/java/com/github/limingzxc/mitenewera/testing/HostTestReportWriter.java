package com.github.limingzxc.mitenewera.testing;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** JUnit-compatible evidence from assertions executed inside a running Forge host. */
public final class HostTestReportWriter {

    private HostTestReportWriter() {}

    public static void write(Path target, HostRuleTestRunner.Report report) throws IOException {
        Path parent = target.toAbsolutePath()
            .getParent();
        if (parent != null) Files.createDirectories(parent);
        Files.write(target, toXml(report).getBytes(StandardCharsets.UTF_8));
    }

    public static String toXml(HostRuleTestRunner.Report report) {
        boolean empty = report.getTotal() == 0;
        StringBuilder xml = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        xml.append("<testsuite name=\"MNE.ForgeHost\" tests=\"")
            .append(empty ? 1 : report.getTotal())
            .append("\" failures=\"")
            .append(empty ? 1 : report.getFailed())
            .append("\" errors=\"0\" skipped=\"0\">\n");
        if (empty) {
            xml.append(
                "<testcase name=\"A04-required-host-checks\"><failure message=\"Zero host checks registered\"/></testcase>\n");
        }
        for (HostRuleTestRunner.Result result : report.getResults()) {
            xml.append("<testcase classname=\"MNE.ForgeHost\" name=\"")
                .append(escape(result.getId()))
                .append("\">");
            if (!result.isPassed()) {
                xml.append("<failure message=\"")
                    .append(escape(String.valueOf(result.getFailure())))
                    .append("\">");
                for (StackTraceElement frame : result.getFailure()
                    .getStackTrace()) {
                    xml.append(escape("\n at " + frame));
                }
                xml.append("</failure>");
            }
            xml.append("</testcase>\n");
        }
        return xml.append("</testsuite>\n")
            .toString();
    }

    private static String escape(String value) {
        return value.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;");
    }
}
