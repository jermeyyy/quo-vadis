package com.jermey.quo.vadis.gradle

import com.jermey.quo.vadis.gradle.internal.findGeneratedConfigs
import org.gradle.api.Project
import org.gradle.api.provider.Provider
import org.gradle.kotlin.dsl.getByType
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
            // IDEs read the compiler plugins of commonMain from the metadata compilation "main", which builds skip.
            KotlinPlatformType.common -> name == "commonMain" || name == KotlinCompilation.MAIN_COMPILATION_NAME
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
            if (this is KotlinCompile) rebuildWhenDependencyConfigsChange(this)
        }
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
     * The generated config lists the configs of other modules. An incremental build that only finds a new or removed
     * config doesn't call the compiler plugin, but Kotlin rebuilds the module when another input has changed.
     */
    private fun rebuildWhenDependencyConfigsChange(task: KotlinCompile) {
        task.inputs.property("quoVadis.dependencyConfigs", task.libraries.elements.map(::findGeneratedConfigs))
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
