package com.jermey.quo.vadis.compiler

import com.jermey.quo.vadis.core.codegen.GeneratedNavigationConfig
import org.gradle.testkit.runner.BuildResult
import org.gradle.testkit.runner.GradleRunner
import org.intellij.lang.annotations.Language
import java.io.File
import java.net.URLClassLoader

/**
 * A multiplatform project in [root] with a desktop target, which the Quo Vadis Gradle plugin builds with the compiler
 * backend. Its module `api` is a plain dependency without generated code.
 *
 * With [incrementalCommonSources], Kotlin also compiles common source sets incrementally. By default, a change in
 * them rebuilds the module.
 */
internal class GradleTestProject(private val root: File, private val incrementalCommonSources: Boolean = false) {

    private val classes = root.resolve(CLASSES)
    private val apiClasses = root.resolve("api/$CLASSES")

    init {
        val libraries = testClasspath.filter { file -> TOOLS.none(file.name::startsWith) }
        root.resolve("libraries.txt").writeText(libraries.joinToString("\n"))
        installCompilerPlugin()
        write("gradle.properties", "kotlin.compiler.execution.strategy=in-process\norg.gradle.jvmargs=-Xmx1g")
        write(
            "settings.gradle.kts",
            """
            dependencyResolutionManagement {
                repositories {
                    maven(uri("repository"))
                    mavenCentral()
                    google()
                }
            }
            include("api")
            """
        )
        write(
            "build.gradle.kts",
            """
            import com.jermey.quo.vadis.gradle.QuoVadisBackend
            import com.jermey.quo.vadis.gradle.QuoVadisExtension
            import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

            buildscript {
                repositories {
                    mavenCentral()
                    google()
                }
                dependencies {
                    classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:$KOTLIN_VERSION")
                    classpath("org.jetbrains.kotlin:compose-compiler-gradle-plugin:$KOTLIN_VERSION")
                    classpath(files(${gradlePluginClasses.joinToString { "\"${it.invariantSeparatorsPath}\"" }}))
                }
            }

            allprojects {
                apply(plugin = "org.jetbrains.kotlin.multiplatform")
                configure<KotlinMultiplatformExtension> {
                    jvm("desktop")
                    sourceSets.getByName("desktopMain").dependencies {
                        implementation(files(rootProject.file("libraries.txt").readLines()))
                        if (project != rootProject) return@dependencies
                        implementation(project(":api"))
                    }
                }
            }

            apply(plugin = "org.jetbrains.kotlin.plugin.compose")
            apply(plugin = "io.github.jermeyyy.quo-vadis")
            configure<QuoVadisExtension> {
                backend.set(QuoVadisBackend.COMPILER)
                modulePrefix.set("$TEST_PREFIX")
            }
            """
        )
    }

    fun common(name: String, @Language("kotlin") source: String) = write("src/commonMain/kotlin/$name.kt", source)

    fun desktop(name: String, @Language("kotlin") source: String) = write("src/desktopMain/kotlin/$name.kt", source)

    fun api(@Language("kotlin") source: String) = write("api/src/desktopMain/kotlin/Api.kt", source)

    fun deleteCommon(name: String) = check(root.resolve("src/commonMain/kotlin/$name.kt").delete())

    fun deleteDesktop(name: String) = check(root.resolve("src/desktopMain/kotlin/$name.kt").delete())

    fun build(): BuildResult = runner().build()

    fun buildAndFail(): BuildResult = runner().buildAndFail()

    /** Loads the compiled module, and calls [block] with its navigation config. */
    fun <T> withConfig(block: (GeneratedNavigationConfig) -> T): T {
        val urls = listOf(classes, apiClasses).map { it.toURI().toURL() }.toTypedArray()
        return URLClassLoader(urls, javaClass.classLoader).use { loader ->
            val config = loader.loadClass("${GeneratedNames.PACKAGE}.${TEST_PREFIX}NavigationConfig")
            block(config.getField("INSTANCE").get(null) as GeneratedNavigationConfig)
        }
    }

    /** Returns which of [classNames] are compiled again while [block] runs. */
    fun recompiled(vararg classNames: String, block: () -> Unit): Set<String> {
        val files = classNames.associateWith { classes.resolve("${it.replace('.', '/')}.class") }
        files.values.forEach { check(it.setLastModified(MARKER)) { "$it doesn't exist" } }
        block()
        return files.filterValues { it.lastModified() != MARKER }.keys
    }

    private fun runner(): GradleRunner = GradleRunner.create()
        .withProjectDir(root)
        .withGradleInstallation(File(property("gradleHome")))
        .withTestKitDir(File(property("testKitDir")))
        .withArguments(
            ":compileKotlinDesktop",
            "-Pkotlin.jvm.enableIncrementalCompilationOfCommonSources=$incrementalCommonSources"
        )

    /** The Gradle plugin adds the compiler plugin with its own version, so it must be in a Maven repository. */
    private fun installCompilerPlugin() {
        val version = URLClassLoader(gradlePluginClasses.map { it.toURI().toURL() }.toTypedArray(), null).use {
            it.loadClass("com.jermey.quo.vadis.gradle.BuildConfig").getField("VERSION").get(null)
        }
        val artifact = "quo-vadis-compiler-plugin"
        val directory = "repository/io/github/jermeyyy/$artifact/$version"
        write(
            "$directory/$artifact-$version.pom",
            """
            <project>
                <modelVersion>4.0.0</modelVersion>
                <groupId>io.github.jermeyyy</groupId>
                <artifactId>$artifact</artifactId>
                <version>$version</version>
            </project>
            """
        )
        File(property("compilerPluginJar")).copyTo(root.resolve("$directory/$artifact-$version.jar"))
    }

    private fun write(path: String, content: String) = root.resolve(path).run {
        parentFile.mkdirs()
        writeText(content.trimIndent())
    }

    private companion object {
        const val CLASSES = "build/classes/kotlin/desktop/main"
        const val MARKER = 1_000_000_000_000L
        val KOTLIN_VERSION = property("kotlinVersion")

        /** Libraries of the tests themselves, which the project doesn't need. */
        val TOOLS = listOf("kotlin-compiler", "kotlin-compose-compiler", "kotest", "junit", "gradle", "byte-buddy")

        val gradlePluginClasses = property("gradlePluginClasses").split(File.pathSeparator).map(::File)
        val testClasspath = System.getProperty("java.class.path").split(File.pathSeparator).map(::File)
            .filter { it.extension == "jar" }

        fun property(name: String): String = checkNotNull(System.getProperty("quoVadis.test.$name"))
    }
}
