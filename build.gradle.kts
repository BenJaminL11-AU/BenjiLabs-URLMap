plugins { java }

group = "xyz.benjilabs"
version = file("src/main/resources/plugin.yml").readLines()
    .single { it.startsWith("version: ") }.substringAfter(": ").trim().trim('\'')

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

java { toolchain.languageVersion.set(JavaLanguageVersion.of(25)) }
tasks.withType<JavaCompile>().configureEach { options.encoding = "UTF-8" }

dependencies {
    compileOnly("io.papermc.paper:paper-api:26.4.build.64-alpha")
    testImplementation("io.papermc.paper:paper-api:26.4.build.64-alpha")
    implementation("com.squareup.okhttp3:okhttp-jvm:5.5.1")
}

tasks.jar {
    manifest.attributes("Implementation-Vendor" to "BenjiLabs", "Implementation-Version" to project.version)
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    exclude("module-info.class", "META-INF/versions/**/module-info.class", "META-INF/*.SF", "META-INF/*.RSA", "META-INF/*.DSA")
    from({ configurations.runtimeClasspath.get().map { zipTree(it) } })
}

// The project uses standalone assertion checks instead of a JUnit engine.
tasks.test { enabled = false }
val checks = mapOf(
    "pluginCheck" to "lab.Check",
    "releaseCheck" to "lab.ReleaseCheck",
    "migrationCheck" to "xyz.benjilabs.suite.MigrationCheck"
)
checks.forEach { (taskName, entry) ->
    val runCheck = tasks.register<JavaExec>(taskName) {
        dependsOn(tasks.testClasses)
        classpath = sourceSets["test"].runtimeClasspath
        mainClass.set(entry)
        enableAssertions = true
    }
    tasks.check { dependsOn(runCheck) }
}
