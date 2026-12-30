package com.jermey.quo.vadis.gradle

import com.jermey.quo.vadis.gradle.internal.toCamelCase
import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.create

/**
 * Gradle plugin that generates the navigation code of a Kotlin Multiplatform module from Quo Vadis annotations.
 *
 * The [backend][QuoVadisExtension.backend] decides how:
 * - [QuoVadisBackend.KSP] (default) runs quo-vadis-ksp over `commonMain`, registers the generated sources and sets up
 *   the task dependencies. It needs the KSP plugin.
 * - [QuoVadisBackend.COMPILER] adds the Quo Vadis compiler plugin to the module's main compilations. It needs the
 *   Kotlin version that the Quo Vadis release was built with, and fails the build with any other version.
 *
 * Usage:
 * ```kotlin
 * plugins {
 *     alias(libs.plugins.kotlinMultiplatform)
 *     alias(libs.plugins.ksp) // not needed for the compiler backend
 *     alias(libs.plugins.quoVadis)
 * }
 *
 * // Optional configuration:
 * quoVadis {
 *     modulePrefix = "customPrefix"
 *     backend = QuoVadisBackend.COMPILER
 *     useLocalKsp = true // for development
 *     kspValidation = false // disable validation for debugging
 * }
 * ```
 */
class QuoVadisPlugin : Plugin<Project> {

    override fun apply(project: Project) {
        // Create extension
        val extension = project.extensions.create<QuoVadisExtension>("quoVadis")

        // Set defaults
        extension.modulePrefix.convention(project.name.toCamelCase())
        extension.useLocalKsp.convention(false)
        extension.apiModule.convention(false)
        extension.kspValidation.convention(true)

        extension.backend.convention(
            project.providers.gradleProperty(BACKEND_PROPERTY).map(::parseBackend).orElse(QuoVadisBackend.KSP)
        )

        // The Kotlin plugin collects compiler plugins when it sets up its compilations, before afterEvaluate.
        project.pluginManager.withPlugin(KMP_PLUGIN) {
            project.pluginManager.apply(QuoVadisCompilerSupportPlugin::class.java)
        }

        project.afterEvaluate {
            requirePlugin(project, KMP_PLUGIN, "Kotlin Multiplatform")
            when (extension.backend.get()) {
                QuoVadisBackend.KSP -> {
                    requirePlugin(project, KSP_PLUGIN, "KSP")
                    KspBackend.configure(project, extension)
                }
                QuoVadisBackend.COMPILER -> requireSupportedKotlin(project)
            }
        }
    }

    private fun parseBackend(value: String): QuoVadisBackend =
        QuoVadisBackend.entries.find { it.name.equals(value, ignoreCase = true) }
            ?: throw GradleException("Unknown $BACKEND_PROPERTY '$value'. Use 'ksp' or 'compiler'.")

    private fun requirePlugin(project: Project, id: String, description: String) {
        if (!project.pluginManager.hasPlugin(id)) {
            throw GradleException(
                "Quo Vadis plugin requires the $description plugin. " +
                    "Please apply '$id' plugin before 'io.github.jermeyyy.quo-vadis'."
            )
        }
    }

    private companion object {
        const val KSP_PLUGIN = "com.google.devtools.ksp"
        const val KMP_PLUGIN = "org.jetbrains.kotlin.multiplatform"

        /** Gradle property with the default backend for all modules, `ksp` or `compiler`. */
        const val BACKEND_PROPERTY = "quoVadis.backend"
    }
}
