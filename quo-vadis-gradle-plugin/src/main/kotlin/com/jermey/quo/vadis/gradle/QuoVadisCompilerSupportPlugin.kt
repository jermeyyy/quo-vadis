package com.jermey.quo.vadis.gradle

import org.gradle.api.Project
import org.gradle.api.provider.Provider
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.plugin.KotlinCompilation
import org.jetbrains.kotlin.gradle.plugin.KotlinCompilerPluginSupportPlugin
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType
import org.jetbrains.kotlin.gradle.plugin.SubpluginArtifact
import org.jetbrains.kotlin.gradle.plugin.SubpluginOption
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

/**
 * Adds the Quo Vadis compiler plugin to the Kotlin compilations of modules that use [QuoVadisBackend.COMPILER].
 *
 * [QuoVadisPlugin] applies this plugin once the Kotlin plugin is there. Builds don't apply it themselves.
 */
class QuoVadisCompilerSupportPlugin : KotlinCompilerPluginSupportPlugin {

    override fun apply(target: Project) = Unit

    override fun isApplicable(kotlinCompilation: KotlinCompilation<*>): Boolean =
        kotlinCompilation.quoVadis.backend.get() == QuoVadisBackend.COMPILER && kotlinCompilation.isMain

    /** Tests and shared platform source sets would generate a second configuration without destinations. */
    private val KotlinCompilation<*>.isMain: Boolean
        get() = when (platformType) {
            KotlinPlatformType.common -> name == "commonMain"
            KotlinPlatformType.androidJvm -> !isAndroidTest(name)
            else -> name == KotlinCompilation.MAIN_COMPILATION_NAME
        }

    override fun applyToCompilation(kotlinCompilation: KotlinCompilation<*>): Provider<List<SubpluginOption>> {
        val project = kotlinCompilation.target.project
        val extension = kotlinCompilation.quoVadis
        kotlinCompilation.compileTaskProvider.configure {
            // Compose must see the generated composable calls.
            if (project.pluginManager.hasPlugin(COMPOSE_GRADLE_PLUGIN)) {
                compilerOptions.freeCompilerArgs.add("-Xcompiler-plugin-order=$PLUGIN_ID>$COMPOSE_PLUGIN_ID")
            }
        }
        disableIncrementalCompilation(project, kotlinCompilation.compileKotlinTaskName)
        if (extension.useLocalKsp.get()) useLocalCompilerPlugin(project)
        return project.provider {
            listOf(
                SubpluginOption("modulePrefix", extension.modulePrefix.get()),
                SubpluginOption("apiModule", extension.apiModule.get().toString()),
                SubpluginOption("validation", extension.kspValidation.get().toString())
            )
        }
    }

    /**
     * The generated code depends on all annotated declarations of the module, but an incremental build only passes the
     * changed files to the compiler, so the others would be missing from the navigation configuration.
     */
    private fun disableIncrementalCompilation(project: Project, taskName: String) {
        project.tasks.withType<KotlinCompile>().configureEach {
            if (name == taskName) incremental = false
        }
    }

    private fun useLocalCompilerPlugin(project: Project) {
        project.configurations.configureEach {
            if (name.contains("CompilerPluginClasspath")) {
                resolutionStrategy.dependencySubstitution {
                    substitute(module("$GROUP:$ARTIFACT")).using(project(":$ARTIFACT"))
                }
            }
        }
    }

    override fun getCompilerPluginId(): String = PLUGIN_ID

    override fun getPluginArtifact(): SubpluginArtifact = SubpluginArtifact(GROUP, ARTIFACT, BuildConfig.VERSION)

    private val KotlinCompilation<*>.quoVadis: QuoVadisExtension
        get() = target.project.extensions.getByType<QuoVadisExtension>()

    private companion object {
        const val PLUGIN_ID = "io.github.jermeyyy.quo-vadis"
        const val GROUP = "io.github.jermeyyy"
        const val ARTIFACT = "quo-vadis-compiler-plugin"
        const val COMPOSE_PLUGIN_ID = "androidx.compose.compiler.plugins.kotlin"
        const val COMPOSE_GRADLE_PLUGIN = "org.jetbrains.kotlin.plugin.compose"
    }
}

/** True for names such as `hostTest` and `debugUnitTest`, but not for a variant such as `latestRelease`. */
internal fun isAndroidTest(compilationName: String): Boolean =
    compilationName == "test" || compilationName.endsWith("Test") || compilationName.endsWith("TestFixtures")
