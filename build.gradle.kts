import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.PosixFilePermissions

plugins {
    java
    jacoco
    // Bundles bStats into the plugin jar under this plugin's own package (see shadowJar below).
    id("com.gradleup.shadow") version "9.6.1"
}

group = "com.exigentsol"
version = "3.5.0"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

// The newest Paper API to build and test against, and the oldest Paper build the plugin supports
// (PaperSupport.MIN_BUILD: Paper added the golem sorting event in 26.3 build 190).
val paperApi = "26.4.1.build.103-beta"
val minPaperApi = "26.3.build.190-stable"
// The Paper API the unit tests run on: MockBukkit has no 26.4 build yet, and the newest one
// (mockbukkit-v26.3) refuses any other API. Paper 26.4 itself is tested on pluginDev (tools/itest).
val testPaperApi = "26.3.build.279-stable"

// The oldest supported API, used only to check the plugin still compiles against it.
val minPaper: Configuration by configurations.creating

dependencies {
    compileOnly("io.papermc.paper:paper-api:$paperApi")
    // Anonymous usage statistics (bstats.org), bundled into the jar.
    implementation("org.bstats:bstats-bukkit:3.2.1")
    testImplementation("io.papermc.paper:paper-api:$testPaperApi")
    minPaper("io.papermc.paper:paper-api:$minPaperApi")
    // A fake Paper server for unit tests of the code that calls the Paper API.
    testImplementation("org.mockbukkit.mockbukkit:mockbukkit-v26.3:4.134.1")
    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
    // Unit tests never start bStats (it would send reports from the test JVM).
    systemProperty("coppergolemclerk.noUsageStats", "true")
    // MockBukkit reports Paper API it hasn't implemented as a skipped test: fail instead of
    // letting a whole test class go quietly green.
    addTestListener(object : TestListener {
        override fun beforeSuite(suite: TestDescriptor) {}
        override fun beforeTest(testDescriptor: TestDescriptor) {}
        override fun afterTest(testDescriptor: TestDescriptor, result: TestResult) {}
        override fun afterSuite(suite: TestDescriptor, result: TestResult) {
            if (suite.parent == null && result.skippedTestCount > 0) {
                throw GradleException("${result.skippedTestCount} unit test(s) were skipped (MockBukkit lacks some API?)."
                    + " See build/reports/tests/test/index.html")
            }
        }
    })
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

// The plugin jar is the shadow jar: the plugin plus bStats, moved into this plugin's package so
// it can't clash with another plugin's copy. It keeps the plain name CopperGolemClerk-<version>.jar.
tasks.shadowJar {
    archiveClassifier.set("")
    relocate("org.bstats", "com.exigentsol.coppergolemclerk.bstats")
}
tasks.jar {
    enabled = false // the shadow jar replaces it
}
tasks.assemble {
    dependsOn(tasks.shadowJar)
}

// Code coverage of the unit tests: ./gradlew test jacocoTestReport, then open
// build/reports/jacoco/test/html/index.html (CSV and XML next to it for scripts).
jacoco {
    toolVersion = "0.8.14"
}

tasks.jacocoTestReport {
    dependsOn(tasks.test)
    reports {
        xml.required.set(true)
        csv.required.set(true)
        html.required.set(true)
    }
}

// Coverage of the in-game tests: run pluginDev with the JaCoCo agent (see tools/itest/README.md,
// "Code coverage"), then ./gradlew jacocoItestReport -PitestExec=<.exec file> -PitestClasses=<dumped classes>.
// It merges in the unit tests' data when there is some (./gradlew test first).
// The classes must be the ones that ran on the server: build the same commit.
val jacocoItestReport by tasks.registering(JacocoReport::class) {
    description = "Coverage report for the in-game tests (and the unit tests, if they ran)."
    group = "verification"
    val itestExec = providers.gradleProperty("itestExec").orElse("/opt/minecraft/pluginDev/coverage/itest.exec")
    executionData(files(itestExec, layout.buildDirectory.file("jacoco/test.exec")).filter { it.isFile })
    sourceSets(sourceSets.main.get())
    // Paper changes plugin classes as it loads them, so the report needs the classes as the agent
    // saw them: give the agent classdumpdir=<dir> and pass -PitestClasses=<dir>.
    providers.gradleProperty("itestClasses").orNull?.let { dir ->
        classDirectories.setFrom(fileTree(dir).matching { include("com/exigentsol/**") })
    }
    reports {
        xml.required.set(true)
        csv.required.set(true)
        html.required.set(true)
        html.outputLocation.set(layout.buildDirectory.dir("reports/jacoco/itest/html"))
        xml.outputLocation.set(layout.buildDirectory.file("reports/jacoco/itest/itest.xml"))
        csv.outputLocation.set(layout.buildDirectory.file("reports/jacoco/itest/itest.csv"))
    }
}

tasks.processResources {
    // Rebuild plugin.yml when the version changes (otherwise Gradle reuses the old one).
    // Read here, not while the task runs: Gradle 10 refuses that.
    val pluginVersion = project.version
    inputs.property("version", pluginVersion)
    filesMatching("plugin.yml") {
        expand("version" to pluginVersion)
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.addAll(listOf("-Xlint:deprecation", "-Xlint:removal"))
}

// "Requires Paper 26.3 build 190 or newer" stays true only if the plugin uses nothing Paper
// added later. Compile the plugin against build 190's API as part of `check` (and so `build`):
// anything newer fails here instead of on someone's server.
val compileAgainstMinPaper by tasks.registering(JavaCompile::class) {
    description = "Compiles the plugin against the oldest supported Paper API ($minPaperApi)."
    group = "verification"
    source = sourceSets.main.get().java
    classpath = minPaper + configurations.runtimeClasspath.get() // runtimeClasspath: the bundled bStats
    destinationDirectory.set(layout.buildDirectory.dir("min-paper-classes"))
    javaCompiler.set(javaToolchains.compilerFor { languageVersion.set(JavaLanguageVersion.of(25)) })
}

tasks.check {
    dependsOn(compileAgainstMinPaper)
}

// Copy the built jar into the pluginDev test server. Then: sudo systemctl restart mcd
// Writes a temp file and renames it over the old jar, so the running server keeps
// its open copy intact until the restart.
tasks.register("deploy") {
    dependsOn(tasks.shadowJar)
    val jarFile = tasks.shadowJar.flatMap { it.archiveFile }
    doLast {
        val src = jarFile.get().asFile.toPath()
        val dir = Path.of("/opt/minecraft/pluginDev/plugins")
        val tmp = Files.createTempFile(dir, ".deploy-", ".tmp")
        Files.copy(src, tmp, StandardCopyOption.REPLACE_EXISTING)
        // Readable by the minecraft group (the server runs as user minecraft).
        Files.setPosixFilePermissions(tmp, PosixFilePermissions.fromString("rw-rw-r--"))
        Files.move(tmp, dir.resolve(src.fileName),
            StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        // Remove other versions' jars, or the server would load the plugin twice.
        // SmartCopperGolems-*.jar is this plugin under its old name.
        Files.newDirectoryStream(dir, "{CopperGolemClerk,SmartCopperGolems}-*.jar").use { jars ->
            for (old in jars) {
                if (old.fileName != src.fileName) {
                    Files.delete(old)
                    println("Removed old ${old.fileName}")
                }
            }
        }
        println("Deployed ${src.fileName}. Restart with: sudo systemctl restart mcd")
    }
}
