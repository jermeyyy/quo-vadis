package com.jermey.quo.vadis.compiler

import org.gradle.testkit.runner.BuildResult
import org.gradle.testkit.runner.TaskOutcome
import java.io.File

/** A way to generate navigation code. */
internal enum class Backend(val prefix: String) {
    KSP("ksp"),
    COMPILER("compiler");

    /** Name of the Gradle module that compiles the sources of [name] with this backend. */
    fun module(name: String): String = "$prefix-$name"
}

/**
 * A build in [root] that compiles the sources in the `parity` test resources once with each [Backend]. Each directory
 * there is a module. Each directory in `uncompilable` is also a module of its own.
 */
internal class ParityProject(root: File) : GradleTestBuild(root) {

    /** Each of them holds one mistake that KSP doesn't find, but that makes its generated code invalid. */
    val uncompilableCases: List<String>

    init {
        val sources = File(checkNotNull(javaClass.getResource("/$SOURCES")).toURI())
        sources.copyRecursively(root.resolve(SOURCES))
        uncompilableCases = sources.resolve("uncompilable").list().orEmpty().map { "uncompilable-$it" }
        val modules = sources.list().orEmpty().toList() + uncompilableCases
        writeSettings(*Backend.entries.flatMap { backend -> modules.map(backend::module) }.toTypedArray())
        write("build.gradle.kts", buildScript())
    }

    private fun buildScript() =
        """
        import com.google.devtools.ksp.gradle.KspExtension
        import com.jermey.quo.vadis.gradle.QuoVadisBackend
        import com.jermey.quo.vadis.gradle.QuoVadisExtension
        import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

        $buildscript

        subprojects {
            val backendName = name.substringBefore('-')
            val module = name.substringAfter('-')
            val prefix = if (module == "api") "Api" else "$TEST_PREFIX"

            apply(plugin = "org.jetbrains.kotlin.multiplatform")
            apply(plugin = "org.jetbrains.kotlin.plugin.compose")
            configure<KotlinMultiplatformExtension> {
                jvm("desktop")
                sourceSets.getByName("desktopMain") {
                    kotlin.srcDir(rootProject.file("$SOURCES/" + module.replace('-', '/')))
                    dependencies {
                        implementation(files(rootProject.file("$LIBRARIES").readLines()))
                        if (module == "app") implementation(project(":" + backendName + "-api"))
                    }
                }
            }
            if (backendName == "${Backend.KSP.prefix}") {
                // Without the Quo Vadis plugin, which runs KSP only for commonMain and needs published klibs for that
                apply(plugin = "com.google.devtools.ksp")
                dependencies.add("kspDesktop", files("${property("kspProcessor")}".split(File.pathSeparator)))
                configure<KspExtension> {
                    arg("quoVadis.modulePrefix", prefix)
                    arg("quoVadis.apiModule", (module != "strict").toString())
                }
            } else {
                apply(plugin = "io.github.jermeyyy.quo-vadis")
                configure<QuoVadisExtension> {
                    backend.set(QuoVadisBackend.COMPILER)
                    modulePrefix.set(prefix)
                    apiModule.set(module != "strict")
                }
            }
        }
        """

    /** Compiles [modules], also if some of them fail. */
    fun compile(modules: List<String>): ParityResult =
        ParityResult(runner(*modules.map { ":$it:$COMPILE_TASK" }.toTypedArray(), "--continue").run())

    /** Loads the classes that [backend] compiled for the module `app`, and calls [block] with them. */
    fun <T> withApp(backend: Backend, block: (ClassLoader) -> T): T =
        withClasses(listOf("app", "api").map { root.resolve("${backend.module(it)}/$CLASSES") }, block)

    private companion object {
        const val SOURCES = "parity"
        const val CLASSES = "build/classes/kotlin/desktop/main"
    }
}

private const val COMPILE_TASK = "compileKotlinDesktop"

/** The result of a [ParityProject] build. */
internal class ParityResult(private val result: BuildResult) {

    val output: String get() = result.output

    fun isCompiled(module: String): Boolean = result.task(":$module:$COMPILE_TASK")?.outcome == TaskOutcome.SUCCESS

    /** Names of the source files of [module] with an error at one of their lines. */
    fun filesWithErrors(module: String): Set<String> = filesWithMessages(module, severity = "e")

    /** Names of the source files of [module] with a warning at one of their lines. */
    fun filesWithWarnings(module: String): Set<String> = filesWithMessages(module, severity = "w")

    private fun filesWithMessages(module: String, severity: String): Set<String> {
        // Such as `e: file:///path/File.kt:3:1 Text` or `e: [ksp] /path/File.kt:3: Text`
        val message = Regex("""^$severity: (?:\[ksp] )?\S*[/\\](\w+)\.kt:\d+""", RegexOption.MULTILINE)
        return output.split("> Task :").filter { it.startsWith("$module:") }
            .flatMap { taskOutput -> message.findAll(taskOutput).map { it.groupValues[1] } }
            .toSet()
    }
}
