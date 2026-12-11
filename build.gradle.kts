
plugins {
    id("com.gtnewhorizons.gtnhconvention")
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}

tasks.test {
    useJUnit()
    outputs.upToDateWhen { false }
    testLogging {
        events("passed", "skipped", "failed")
    }
    doLast {
        val reportFiles = reports.junitXml.outputLocation.get().asFile.walkTopDown()
            .filter { it.isFile && it.extension == "xml" }
            .toList()
        check(reportFiles.isNotEmpty()) { "JUnit produced no XML test reports" }

        var executed = 0
        var skipped = 0
        reportFiles.forEach { report ->
            val suite = javax.xml.parsers.DocumentBuilderFactory.newInstance()
                .newDocumentBuilder()
                .parse(report)
                .documentElement
            executed += suite.getAttribute("tests").toInt()
            skipped += suite.getAttribute("skipped").toInt()
        }
        check(executed > 0) { "JUnit discovered zero tests" }
        check(skipped == 0) { "JUnit skipped $skipped tests" }
    }
}
