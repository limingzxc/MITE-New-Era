import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.BasicFileAttributes
import java.security.MessageDigest
import java.util.UUID
import javax.xml.parsers.DocumentBuilderFactory
import groovy.json.JsonOutput
import org.w3c.dom.Element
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

// Opt-in disposable Forge server checks. The assertions run in the actual transformed host.
val automatedHostTests = providers.gradleProperty("hostTests").isPresent
val generationTests = providers.gradleProperty("generationTests").isPresent
val trialFixtures = providers.gradleProperty("trialFixtures").isPresent || generationTests
fun managedRunMatches(worktrees: Path, projectRoot: Path, ticks: Long, runtime: Path,
                      run: Path, home: Path, temp: Path): Boolean {
    val label = projectRoot.parent.fileName.toString()
    val tag = "$label-$ticks"
    return projectRoot.parent.parent == worktrees && projectRoot.fileName.toString() == "MITE-New-Era" &&
        label.matches(Regex("[a-zA-Z0-9_-]+")) && home == runtime.resolve("gradle") &&
        run == runtime.resolve("trees/$tag/run") && temp == runtime.resolve("tmp/$tag")
}

// A Windows junction is not necessarily reported as a symbolic link. Check every physical component.
fun physicalEntry(path: Path): Boolean {
    val attrs = Files.readAttributes(path, BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
    return !attrs.isSymbolicLink && !attrs.isOther && path.toRealPath() == path
}

fun physicalDirectory(path: Path): Boolean =
    Files.notExists(path, LinkOption.NOFOLLOW_LINKS) || (Files.isDirectory(path) && physicalEntry(path))

fun checkedRunRoot(): Path {
    val projectRoot = layout.projectDirectory.asFile.toPath().toRealPath()
    val local = projectRoot.resolve("run")
    if (physicalDirectory(local)) return local
    check(File.separatorChar == '\\' && !Files.isSymbolicLink(local) && Files.isDirectory(local)) {
        "Refusing non-managed run link: $local"
    }
    val worktrees = File("C:/Users/PC/.codex/worktrees").toPath()
    val runtime = File("D:/MITE-Codex-Storage/runtime").toPath()
    val home = File(checkNotNull(System.getenv("GRADLE_USER_HOME"))).toPath()
    val temp = File(checkNotNull(System.getenv("TEMP"))).toPath()
    val created = Files.readAttributes(projectRoot, BasicFileAttributes::class.java).creationTime().toInstant()
    // .NET CreationTimeUtc.Ticks counts 100 ns intervals from 0001-01-01.
    val ticks = 621355968000000000L + created.epochSecond * 10000000L + created.nano / 100
    val run = local.toRealPath()
    check(managedRunMatches(worktrees, projectRoot, ticks, runtime, run, home, temp) &&
        layout.projectDirectory.asFile.toPath().toAbsolutePath().normalize() == projectRoot &&
        gradle.gradleUserHomeDir.toPath().toRealPath() == home &&
        listOf(projectRoot, home, temp, run).all { path ->
            Files.isDirectory(path) && generateSequence(path) { it.parent }.all(::physicalDirectory)
        }) { "Refusing unverified managed run directory: $local -> $run (TEMP=$temp)" }
    return run
}

fun checkedIsolatedModsDirectory(taskName: String, runDirectory: File): File {
    val runRoot = checkedRunRoot()
    val isolatedRun = runDirectory.toPath().toAbsolutePath().normalize()
    val isolatedMods = isolatedRun.resolve("mods")
    check(isolatedRun.parent == runRoot &&
        isolatedRun.fileName.toString() in setOf("host-tests-$taskName", "client-smoke-$taskName",
            "camp-smoke-$taskName", "copper-camp") &&
        listOf(runRoot, isolatedRun, isolatedMods).all(::physicalDirectory)) {
        "Refusing linked or non-isolated run/mods directory: $isolatedMods"
    }
    // Refuse nested redirects before touching a world, writing server.properties or replacing stale mods.
    if (Files.exists(isolatedRun)) {
        Files.walk(isolatedRun).use { paths ->
            paths.forEach { path ->
                check(physicalEntry(path)) {
                    "Refusing redirected host fixture entry: $path"
                }
            }
        }
    }
    return isolatedMods.toFile()
}

val verifyHostIsolation by tasks.registering {
    doLast {
        val runtime = layout.buildDirectory.get().asFile.toPath().resolve("fixture-runtime")
        val worktrees = runtime.resolve("worktrees")
        val home = runtime.resolve("gradle")
        for (label in listOf("fcd1", "mit-int-test_1")) {
            val projectRoot = worktrees.resolve("$label/MITE-New-Era")
            val tree = runtime.resolve("trees/$label-123")
            val managed = tree.resolve("run")
            val temp = runtime.resolve("tmp/$label-123")
            fun matches(project: Path = projectRoot, ticks: Long = 123L, run: Path = managed,
                        cache: Path = home, tmp: Path = temp) =
                managedRunMatches(worktrees, project, ticks, runtime, run, cache, tmp)
            check(matches())
            check(!matches(project = worktrees.resolve("other/MITE-New-Era")))
            check(!matches(project = runtime.resolve("$label/MITE-New-Era")))
            check(!matches(ticks = 124L))
            check(!matches(run = tree.resolve("other")))
            check(!matches(cache = runtime.resolve("other")))
            check(!matches(tmp = tree.resolve("tmp")))
            check(!matches(tmp = runtime.resolve("tmp/other-123")))
        }
        val root = checkedRunRoot()
        val server = root.resolve("host-tests-runServer")
        check(checkedIsolatedModsDirectory("runServer", server.toFile()).toPath() == server.resolve("mods"))
        for (invalid in listOf(root.resolve("other"), root.resolve("host-tests-runObfServer"),
            root.resolve("other/host-tests-runServer"), root.parent.resolve("host-tests-runServer"))) {
            check(runCatching { checkedIsolatedModsDirectory("runServer", invalid.toFile()) }
                .exceptionOrNull() is IllegalStateException)
        }
        logger.lifecycle("B04-09 host isolation: managed root and isolated path checks passed")
    }
}
tasks.named("check") { dependsOn(verifyHostIsolation) }

fun stageObfuscatedMods(taskName: String, runDirectory: File) {
    val isolatedMods = checkedIsolatedModsDirectory(taskName, runDirectory)
    val isolatedRun = isolatedMods.parentFile
    val report = layout.buildDirectory.file("reports/delivery/obf-staging-$taskName.json").get().asFile
    Files.deleteIfExists(report.toPath())
    val preparedMods = isolatedRun.parentFile.resolve("obfuscated/mods")
    check(physicalDirectory(preparedMods.parentFile.toPath()) && physicalDirectory(preparedMods.toPath())) {
        "Refusing redirected prepared mods: $preparedMods"
    }
    val mainJar = tasks.named<Jar>("jar").get()
    val currentJarName = "${mainJar.archiveBaseName.get()}-${mainJar.archiveVersion.get()}.jar"
    val currentJar = File(mainJar.destinationDirectory.get().asFile, currentJarName)
    val preparedJar = File(preparedMods, currentJarName)
    val mixinJars = preparedMods.listFiles()?.filter {
        it.isFile && it.name.startsWith("unimixins-") && it.extension == "jar"
    }.orEmpty()
    check(currentJar.isFile && preparedJar.isFile && mixinJars.size == 1) {
        "Prepared obfuscated mods must contain the current MITE jar ($currentJarName) and exactly one UniMixins jar: $preparedMods"
    }
    fun sha256(file: File): String = MessageDigest.getInstance("SHA-256")
        .digest(file.readBytes()).joinToString("") { "%02x".format(it) }
    check(sha256(currentJar) == sha256(preparedJar)) {
        "Prepared MITE jar does not match the current build: $preparedJar"
    }
    // Files.walk does not follow symbolic links; only the verified disposable mods folder is removed.
    val manualCamp = isolatedRun.name == "copper-camp"
    if (isolatedMods.exists() && !manualCamp) {
        Files.walk(isolatedMods.toPath()).use { paths ->
            paths.sorted(Comparator.reverseOrder()).forEach { Files.delete(it) }
        }
    }
    check(isolatedMods.isDirectory || isolatedMods.mkdirs()) { "Could not create isolated mods directory: $isolatedMods" }
    val entries = (listOf(preparedJar) + mixinJars).map { source ->
        val destination = File(isolatedMods, if (!manualCamp) source.name else
            if (source == preparedJar) "mitenewera.jar" else "unimixins.jar")
        check(!Files.isSymbolicLink(destination.toPath()))
        val sourceSha = sha256(source)
        Files.copy(source.toPath(), destination.toPath(), StandardCopyOption.REPLACE_EXISTING)
        val copiedSha = sha256(destination)
        check(sourceSha == copiedSha) { "Staged mod hash mismatch: $destination" }
        mapOf("source" to source.absolutePath, "destination" to destination.absolutePath,
            "source_sha256" to sourceSha, "destination_sha256" to copiedSha)
    }
    report.parentFile.mkdirs()
    report.writeText(JsonOutput.prettyPrint(JsonOutput.toJson(mapOf(
        "task" to taskName, "working_directory" to isolatedRun.absolutePath,
        "current_build_jar" to currentJar.absolutePath, "files" to entries
    ))) + "\n")
}
tasks.withType<JavaExec>().configureEach {
    if (trialFixtures) systemProperty("mitenewera.trialFixtures", "true")
    val taskName = name
    if (taskName in setOf("runServer", "runObfServer") && automatedHostTests) {
        val hostReportFile = layout.buildDirectory.file("test-results/host/TEST-$taskName.xml").get().asFile
        val hostRunDirectory = checkedRunRoot().resolve("host-tests-$taskName").toFile()
        val hostPort = providers.gradleProperty("hostTestPort").orElse("25575").get().toInt()
        require(hostPort in 1..65535) { "Invalid host test port" }
        workingDir(hostRunDirectory)
        standardInput = ByteArrayInputStream(ByteArray(0))
        systemProperty("mitenewera.enableHostTests", "true")
        systemProperty("mitenewera.runHostTests", "true")
        if (generationTests) systemProperty("mitenewera.generationTests", "true")
        systemProperty("mitenewera.hostTestReport", hostReportFile.absolutePath)
        if (providers.gradleProperty("hostTestsFailure").isPresent) {
            systemProperty("mitenewera.verifyMixinFailure", "true")
        }
        doFirst {
            checkedIsolatedModsDirectory(taskName, hostRunDirectory)
            hostRunDirectory.mkdirs()
            Files.deleteIfExists(hostReportFile.toPath())
            if (taskName == "runObfServer") {
                stageObfuscatedMods(taskName, hostRunDirectory)
            }
            // This server binds only to loopback and uses its own disposable world.
            val hostWorld = if (trialFixtures) "host-test-world" else "survival-test-${UUID.randomUUID()}"
            val level = if (generationTests)
                "level-name=g04-${UUID.randomUUID()}\nlevel-type=mitenewera\nlevel-seed=1\ngenerate-structures=true\n"
            else "level-name=$hostWorld\nlevel-type=FLAT\ngenerate-structures=false\n"
            File(hostRunDirectory, "server.properties").writeText(
                "server-ip=127.0.0.1\nserver-port=$hostPort\nonline-mode=false\n" +
                    level +
                    "spawn-animals=false\nspawn-monsters=false\nspawn-npcs=false\nmax-players=2\n"
            )
        }
        doLast {
            check(hostReportFile.isFile) { "Forge host did not produce an assertion report: $hostReportFile" }
            val suite = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(hostReportFile).documentElement
            check(suite.getAttribute("tests").toInt() > 0) { "Forge host executed zero assertions" }
            check(suite.getAttribute("failures").toInt() == 0 && suite.getAttribute("errors").toInt() == 0) {
                "Forge host assertions failed; see $hostReportFile"
            }
            check(suite.getAttribute("skipped").toInt() == 0) { "Forge host skipped required assertions" }
            val cases = suite.getElementsByTagName("testcase")
            val ids = (0 until cases.length).map { (cases.item(it) as Element).getAttribute("name") }.toSet()
            if (generationTests) {
                check(ids == setOf("G04-01-overworld-veins", "G04-02-tunnels", "G04-03-cavern")) {
                    "Missing generation checks: $ids"
                }
                return@doLast
            }
            val required = if (!trialFixtures) setOf("A01-live-startup-probe", "A02-01-item-adapter", "A03-player-state-host",
                "B01-02-progression-bridge", "C01-02-vanilla-repair-guard", "C01-03-copper-material-items", "F01-world-clock-host",
                "C02-01-furnace-output-pickup",
                "C01-04-gravel-material-items",
                "C01-05-gravel-item-metadata",
                "C04-02-gravel-harvest",
                "G03-COW-HIDE",
                "C05-01-ore-provenance",
                "G03-01-sheep-hunt",
                "A00-02-ordinary-world",
                "F06-14-early-deposits",
                "F01-02-rest-and-sleep",
                "E02-01-early-combat",
                "E03-01-respawn-awards",
                "B06-11-survival-labor",
                "F02-02-wheat-cycle",
                "C03-03-timed-harvest",
                "D03-02-survival-furnaces",
                "D06-01-first-pick",
                "D06-03-gather-to-pick",
                "D02-02-live-crafting",
                "A03-02-real-player-clone", "B03-02-nutrition-persistence",
                "B07-foodstats-metabolism-bridge", "C03-02-harvest-host-adapter",
                "B06-10-ground-movement",
                "B06-09-empty-food-movement", "B04-09-ordinary-food-use", "A03-03-corrupt-player-state-load") else setOf("A01-live-startup-probe", "A02-01-item-adapter", "A03-player-state-host",
                "B01-02-progression-bridge", "C01-02-vanilla-repair-guard", "C01-03-copper-material-items", "F01-world-clock-host",
                "F04-02-sleep-metabolism", "F04-03-sleep-path", "F05-04-delayed-blocks", "F05-07-farm-replay",
                "F08-02-biome-climate", "F03-04-spawn-sampling", "G03-01-ghoul-combat", "F02-08-farm-update", "F02-09-bucket-watering", "C02-01-furnace-output-pickup",
                "C01-04-gravel-material-items",
                "C01-05-gravel-item-metadata",
                "C04-02-gravel-drops", "C04-03-tall-grass-seeds",
                "C07-02-copper-wear", "C03-07-copper-instant-mining",
                "C03-08-ore-hardness", "C03-09-layered-hardness", "C07-03-ore-wear",
                "B06-02-movement-costs", "B06-03-server-jump-costs", "B06-05-placement-costs",
                "B06-07-rowing-costs",
                "B06-09-movement-energy",
                "B04-02-representative-food", "B04-03-cooked-beef", "B04-05-wheat-seeds", "B04-07-mushroom-stew",
                "C05-01-copper-ore", "C05-01-piston-origin", "C05-02-copper-ore-explosion", "D03-01-copper-kiln", "D03-02-batch-kiln", "D06-01-trial-crafting", "D06-02-timed-planks", "D06-03-timed-sticks",
                "D04-01-kiln-extraction", "D05-01-copper-bypass", "D05-02-wood-bypass", "D05-03-stick-bypass",
                "G01-01-materials", "G01-02-material-crafting", "G01-02-gravel-ingot", "D05-05-metal-bypass",
                "E02-01-isolated-combat", "E02-02-combat-costs", "E03-03-death-experience",
                "E04-03-trial-repair", "E04-04-copper-repair-adapter",
                "E04-07-copper-repair-claim", "E04-08-anvil-nbt",
                "A03-02-real-player-clone", "B03-02-nutrition-persistence", "B03-03-nutrition-effects", "B05-02-player-effect-ticks", "B05-04-absorption",
                "B07-foodstats-metabolism-bridge", "C03-02-harvest-host-adapter", "C03-03-mining-costs",
                "G04-generator-isolation", "A03-03-corrupt-player-state-load")
            check(ids.containsAll(required)) {
                "Required Forge host check is missing: $ids"
            }
        }
    }
    if (taskName in setOf("runClient", "runObfClient") && providers.gradleProperty("copperCamp").isPresent) {
        check(!providers.gradleProperty("clientSmoke").isPresent)
        val smoke = providers.gradleProperty("campSmoke").isPresent
        val folder = if (smoke) "camp-smoke-$taskName" else "copper-camp"
        val instance = layout.projectDirectory.dir("run/$folder").asFile
        val report = layout.buildDirectory.file("test-results/camp/TEST-$taskName.xml").get().asFile
        workingDir(instance)
        systemProperty("mitenewera.copperCamp", "true")
        // LWJGL 2 opens OpenAL through an ANSI path on Windows. Use the Gradle cache for a non-ASCII checkout.
        if (File.separatorChar == '\\' && projectDir.path.any { it.code > 127 }) {
            val natives = File(gradle.gradleUserHomeDir, "caches/mitenewera/lwjgl2")
            systemProperty("org.lwjgl.librarypath", natives.absolutePath)
            doFirst {
                natives.mkdirs()
                File(projectDir, "run/natives/lwjgl2").listFiles().orEmpty().filter { it.extension == "dll" }
                    .forEach { source ->
                        val target = File(natives, source.name)
                        if (!target.isFile || Files.mismatch(source.toPath(), target.toPath()) != -1L) {
                            Files.copy(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
                        }
                    }
            }
        }
        systemProperty("mitenewera.enableProgressionBridge", "true")
        systemProperty("mitenewera.enableFoodStatsBridge", "true")
        if (smoke) {
            systemProperty("mitenewera.campSmokeReport", report.absolutePath)
            systemProperty("mitenewera.campWorld", "Smoke-" + UUID.randomUUID())
        }
        doFirst {
            checkedIsolatedModsDirectory(taskName, instance)
            instance.mkdirs()
            if (smoke) Files.deleteIfExists(report.toPath())
            val options = File(instance, "options.txt")
            if (smoke || !options.exists()) {
                options.writeText("lang:zh_CN\nrenderDistance:6\noverrideWidth:1280\noverrideHeight:720\n" +
                    "guiScale:2\nchatWidth:0.7\nchatHeightUnfocused:0.28\n")
            }
            if (taskName == "runObfClient") stageObfuscatedMods(taskName, instance)
        }
        if (smoke) doLast {
            check(report.isFile) { "Missing camp playthrough report" }
            val suite = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(report).documentElement
            check(suite.getAttribute("tests").toInt() > 0 &&
                listOf("skipped", "errors", "failures").all { suite.getAttribute(it) == "0" }) {
                "Camp playthrough failed: $report"
            }
        }
    }
    if (taskName in setOf("runClient", "runObfClient") && providers.gradleProperty("clientSmoke").isPresent) {
        val smokeReportFile = layout.buildDirectory.file("test-results/client/TEST-$taskName.xml").get().asFile
        val smokeRunDirectory = checkedRunRoot().resolve("client-smoke-$taskName").toFile()
        workingDir(smokeRunDirectory)
        systemProperty("mitenewera.runClientSmoke", "true")
        systemProperty("mitenewera.clientSmokeReport", smokeReportFile.absolutePath)
        doFirst {
            checkedIsolatedModsDirectory(taskName, smokeRunDirectory)
            smokeRunDirectory.mkdirs()
            Files.deleteIfExists(smokeReportFile.toPath())
            if (taskName == "runObfClient") {
                stageObfuscatedMods(taskName, smokeRunDirectory)
            }
        }
        doLast {
            check(smokeReportFile.isFile) { "Client did not produce a startup report: $smokeReportFile" }
            val suite = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(smokeReportFile).documentElement
            check(suite.getAttribute("tests") == "1" && suite.getAttribute("failures") == "0" &&
                suite.getAttribute("errors") == "0" && suite.getAttribute("skipped") == "0") {
                "Client startup assertion failed; see $smokeReportFile"
            }
            val cases = suite.getElementsByTagName("testcase")
            check(cases.length == 1 && (cases.item(0) as Element).getAttribute("name") == "A01-client-startup") {
                "Required client startup check is missing"
            }
        }
    }
}
