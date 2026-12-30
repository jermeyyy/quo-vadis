import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm")
    alias(libs.plugins.kover)
    alias(libs.plugins.maven.publish)
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

// IntelliJ IDEA and Android Studio 2026.3 and newer only load compiler plugins that declare compatible IDE builds.
// Each IDE has its own build of the Kotlin compiler. Check the range when the Kotlin version changes: the plugin must
// work with the compiler of all these IDEs, or they show errors in projects that use it.
tasks.jar {
    manifest {
        attributes(
            "Kotlin-Compiler-Plugin-Since-Build" to "263",
            "Kotlin-Compiler-Plugin-Until-Build" to "263.*"
        )
    }
}

// The test harness exposes the compiler's plugin API, which is experimental as a whole.
tasks.compileTestKotlin {
    compilerOptions.optIn.add("org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi")
}

/** The KSP processor and its dependencies, which BackendParityTest compares with this plugin. */
val kspProcessor: Configuration by configurations.creating

dependencies {
    kspProcessor(projects.quoVadisKsp)

    compileOnly(libs.kotlin.compiler.embeddable)

    testImplementation(projects.quoVadisAnnotations)
    testImplementation(projects.quoVadisCore)
    testImplementation(libs.kotlin.compiler.embeddable)
    testImplementation(libs.kotlin.compose.compiler.plugin.embeddable)
    testImplementation(gradleTestKit())
    testImplementation(libs.kctfork.core)
    testImplementation(libs.kotest.framework.engine)
    testImplementation(libs.kotest.assertions.core)
    testImplementation(libs.kotest.runner.junit5)
}

kover {
    currentProject {
        instrumentation {
            // The compiler runs inside the tests and reflects over its own fields, so it breaks when instrumented.
            excludedClasses.add("org.jetbrains.kotlin.*")
        }
    }
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}

// IncrementalBuildTest and BackendParityTest run Gradle builds that use the Gradle plugin and this plugin's jar.
tasks.test {
    val gradlePlugin = gradle.includedBuild("quo-vadis-gradle-plugin")
    val gradlePluginClasses = files(
        gradlePlugin.projectDir.resolve("build/classes/kotlin/main"),
        gradlePlugin.projectDir.resolve("build/resources/main")
    )
    val pluginJar = tasks.jar.flatMap { it.archiveFile }
    dependsOn(gradlePlugin.task(":classes"))
    inputs.files(gradlePluginClasses).withPropertyName("gradlePluginClasses").withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.file(pluginJar).withPropertyName("compilerPluginJar").withPathSensitivity(PathSensitivity.NONE)
    inputs.files(kspProcessor).withPropertyName("kspProcessor").withNormalizer(ClasspathNormalizer::class)
    systemProperty("quoVadis.test.gradleHome", checkNotNull(gradle.gradleHomeDir))
    systemProperty("quoVadis.test.gradlePluginClasses", gradlePluginClasses.asPath)
    systemProperty("quoVadis.test.compilerPluginJar", pluginJar.get().asFile)
    systemProperty("quoVadis.test.kotlinVersion", libs.versions.kotlin.get())
    systemProperty("quoVadis.test.kspVersion", libs.versions.ksp.get())
    systemProperty("quoVadis.test.testKitDir", layout.buildDirectory.dir("testkit").get().asFile)
    val kspProcessorPath = objects.fileCollection().from(kspProcessor)
    doFirst { systemProperty("quoVadis.test.kspProcessor", kspProcessorPath.asPath) }
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

mavenPublishing {
    publishToMavenCentral()
    signAllPublications()
    
    pom {
        name.set("Quo Vadis Compiler Plugin")
        description.set("Kotlin compiler plugin that generates Quo Vadis navigation configs")
        url.set("https://github.com/jermeyyy/quo-vadis")
        inceptionYear.set("2025")
        
        licenses {
            license {
                name.set("MIT License")
                url.set("https://opensource.org/licenses/MIT")
                distribution.set("repo")
            }
        }
        
        developers {
            developer {
                id.set("jermeyyy")
                name.set("Karol Celebi")
                url.set("https://github.com/jermeyyy")
            }
        }
        
        scm {
            url.set("https://github.com/jermeyyy/quo-vadis")
            connection.set("scm:git:git://github.com/jermeyyy/quo-vadis.git")
            developerConnection.set("scm:git:ssh://git@github.com/jermeyyy/quo-vadis.git")
        }
    }
}
