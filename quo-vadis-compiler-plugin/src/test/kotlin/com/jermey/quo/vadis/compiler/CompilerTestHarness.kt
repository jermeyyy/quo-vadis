package com.jermey.quo.vadis.compiler

import androidx.compose.compiler.plugins.kotlin.ComposePluginRegistrar
import com.jermey.quo.vadis.core.codegen.GeneratedDeepLinkRegistry
import com.jermey.quo.vadis.core.codegen.GeneratedNavigationConfig
import com.tschuchort.compiletesting.JvmCompilationResult
import com.tschuchort.compiletesting.KotlinCompilation
import com.tschuchort.compiletesting.PluginOption
import com.tschuchort.compiletesting.SourceFile
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import org.intellij.lang.annotations.Language

internal const val TEST_PREFIX = "Test"

/**
 * Compiles [sources] with this plugin and the Compose compiler plugin, in the order that the Gradle plugin sets.
 * Destinations don't need a screen unless [isApiModule] is false.
 */
internal fun compile(
    @Language("kotlin") vararg sources: String,
    modulePrefix: String = TEST_PREFIX,
    dependencies: List<JvmCompilationResult> = emptyList(),
    isApiModule: Boolean = true
): JvmCompilationResult =
    KotlinCompilation().apply {
        this.sources = sources.mapIndexed { index, source -> SourceFile.kotlin("Source$index.kt", source) }
        compilerPluginRegistrars = listOf(QuoVadisCompilerPluginRegistrar(), ComposePluginRegistrar())
        val options = QuoVadisCommandLineProcessor()
        commandLineProcessors = listOf(options)
        pluginOptions = listOf(
            PluginOption(options.pluginId, QuoVadisCommandLineProcessor.OPTION_MODULE_PREFIX, modulePrefix),
            PluginOption(options.pluginId, QuoVadisCommandLineProcessor.OPTION_API_MODULE, "$isApiModule")
        )
        inheritClassPath = true
        classpaths = dependencies.map { it.outputDirectory }
        jvmTarget = "17"
        verbose = false
    }.compile()

/** Compiles [sources] and fails the test with the compiler output if they don't compile. */
internal fun compileSuccessfully(
    @Language("kotlin") vararg sources: String,
    modulePrefix: String = TEST_PREFIX,
    dependencies: List<JvmCompilationResult> = emptyList(),
    isApiModule: Boolean = true
): JvmCompilationResult =
    compile(sources = sources, modulePrefix, dependencies, isApiModule).also {
        withClue(it.messages) { it.exitCode shouldBe KotlinCompilation.ExitCode.OK }
    }

internal val JvmCompilationResult.navigationConfig: GeneratedNavigationConfig get() = navigationConfig(TEST_PREFIX)

internal fun JvmCompilationResult.navigationConfig(modulePrefix: String): GeneratedNavigationConfig =
    generatedObject("${modulePrefix}NavigationConfig")

internal val JvmCompilationResult.deepLinkHandler: GeneratedDeepLinkRegistry
    get() = generatedObject("${TEST_PREFIX}DeepLinkHandler")

private inline fun <reified T> JvmCompilationResult.generatedObject(name: String): T =
    objectInstance("${GeneratedNames.PACKAGE}.$name") as T

/** Returns the instance of the compiled `object` called [className]. */
internal fun JvmCompilationResult.objectInstance(className: String): Any =
    classLoader.loadClass(className).getField("INSTANCE").get(null)
