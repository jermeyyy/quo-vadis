package com.jermey.quo.vadis.compiler

import com.jermey.quo.vadis.core.navigation.config.NavigationConfig
import org.gradle.testkit.runner.BuildResult
import org.intellij.lang.annotations.Language
import java.io.File

/**
 * A multiplatform project in [root] with a desktop target, which the Quo Vadis Gradle plugin builds with the compiler
 * backend. Its module `api` is a plain dependency without generated code.
 *
 * With [incrementalCommonSources], Kotlin also compiles common source sets incrementally. By default, a change in
 * them rebuilds the module.
 */
internal class GradleTestProject(root: File, incrementalCommonSources: Boolean = false) :
    GradleTestBuild(root) {

    private val classes = root.resolve(CLASSES)
    private val apiClasses = root.resolve("api/$CLASSES")
    private val arguments = arrayOf(
        ":compileKotlinDesktop",
        "-Pkotlin.jvm.enableIncrementalCompilationOfCommonSources=$incrementalCommonSources"
    )

    init {
        writeSettings("api")
        write(
            "build.gradle.kts",
            """
            import com.jermey.quo.vadis.gradle.QuoVadisBackend
            import com.jermey.quo.vadis.gradle.QuoVadisExtension
            import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

            $buildscript

            allprojects {
                apply(plugin = "org.jetbrains.kotlin.multiplatform")
                configure<KotlinMultiplatformExtension> {
                    jvm("desktop")
                    sourceSets.getByName("desktopMain").dependencies {
                        implementation(files(rootProject.file("$LIBRARIES").readLines()))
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

    fun build(): BuildResult = runner(*arguments).build()

    fun buildAndFail(): BuildResult = runner(*arguments).buildAndFail()

    /** Loads the compiled module, and calls [block] with its navigation config. */
    fun <T> withConfig(block: (NavigationConfig) -> T): T =
        withClasses(listOf(classes, apiClasses)) { loader -> block(loader.navigationConfig(TEST_PREFIX)) }

    /** Returns which of [classNames] are compiled again while [block] runs. */
    fun recompiled(vararg classNames: String, block: () -> Unit): Set<String> {
        val files = classNames.associateWith { classes.resolve("${it.replace('.', '/')}.class") }
        files.values.forEach { check(it.setLastModified(MARKER)) { "$it doesn't exist" } }
        block()
        return files.filterValues { it.lastModified() != MARKER }.keys
    }

    private companion object {
        const val CLASSES = "build/classes/kotlin/desktop/main"
        const val MARKER = 1_000_000_000_000L
    }
}
