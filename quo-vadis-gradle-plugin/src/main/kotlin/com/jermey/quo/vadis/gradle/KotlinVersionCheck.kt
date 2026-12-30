package com.jermey.quo.vadis.gradle

import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.kotlin.dsl.getByType
import org.jetbrains.kotlin.buildtools.api.ExperimentalBuildToolsApi
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.plugin.getKotlinPluginVersion

/** Fails if [project] uses a Kotlin version that the Quo Vadis compiler plugin wasn't built with. */
@OptIn(ExperimentalKotlinGradlePluginApi::class, ExperimentalBuildToolsApi::class)
internal fun requireSupportedKotlin(project: Project) {
    // Checked first, because Kotlin plugins before 2.2 have no compilerVersion.
    requireSupportedKotlin(project.path, project.getKotlinPluginVersion())
    requireSupportedKotlin(
        project.path,
        project.extensions.getByType<KotlinMultiplatformExtension>().compilerVersion.get()
    )
}

/** The compiler's internals change in every release, so only the exact version is known to work. */
internal fun requireSupportedKotlin(projectPath: String, kotlinVersion: String) {
    if (kotlinVersion == BuildConfig.KOTLIN_VERSION) return
    throw GradleException(
        """
        The compiler plugin of Quo Vadis ${BuildConfig.VERSION} supports only Kotlin ${BuildConfig.KOTLIN_VERSION}, but project '$projectPath' uses Kotlin $kotlinVersion.
        To fix this, do one of the following:
          - Use Kotlin ${BuildConfig.KOTLIN_VERSION}, or a Quo Vadis version that was built with Kotlin $kotlinVersion.
          - Use KSP: set 'backend = QuoVadisBackend.KSP' in the quoVadis block, or remove 'quoVadis.backend=compiler' from gradle.properties, and apply the 'com.google.devtools.ksp' plugin.
        """.trimIndent()
    )
}
