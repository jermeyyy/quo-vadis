package com.jermey.quo.vadis.gradle

import com.google.devtools.ksp.gradle.KspAATask
import com.google.devtools.ksp.gradle.KspExtension
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask

/** Sets up [QuoVadisBackend.KSP]. A separate class, so that builds without KSP never load KSP's types. */
internal object KspBackend {

    /** KSP task that runs quo-vadis-ksp over commonMain and writes the generated sources. */
    private const val KSP_COMMON_METADATA_TASK = "kspCommonMainKotlinMetadata"

    fun configure(project: Project, extension: QuoVadisExtension) {
        // Add KSP dependency
        val kspDependency = if (extension.useLocalKsp.get()) {
            project.dependencies.project(mapOf("path" to ":quo-vadis-ksp"))
        } else {
            "io.github.jermeyyy:quo-vadis-ksp:${BuildConfig.VERSION}"
        }
        project.dependencies.add("kspCommonMainMetadata", kspDependency)

        // Configure KSP arguments
        project.extensions.configure<KspExtension> {
            arg("quoVadis.modulePrefix", extension.modulePrefix.get())
            if (extension.apiModule.get()) {
                arg("quoVadis.apiModule", "true")
            }
            if (!extension.kspValidation.get()) {
                arg("quoVadis.kspValidation", "false")
            }
        }

        // Configure generated source directory for commonMain
        project.extensions.configure<KotlinMultiplatformExtension> {
            sourceSets.getByName("commonMain") {
                kotlin.srcDir("build/generated/ksp/metadata/commonMain/kotlin")
            }
        }

        // Fix task dependencies - ensure KSP runs before compilation
        project.tasks.withType<KotlinCompilationTask<*>>().configureEach {
            if (!name.startsWith("ksp") && !name.contains("Test", ignoreCase = true)) {
                dependsOn(KSP_COMMON_METADATA_TASK)
            }
        }

        // Per-target KSP tasks (kspKotlinDesktop, kspKotlinIosArm64, kspAndroidMain, ...) read the commonMain
        // sources, which include the generated directory registered above. Gradle rejects that as an implicit
        // dependency unless they run after the metadata KSP task.
        project.tasks.withType<KspAATask>().configureEach {
            if (name != KSP_COMMON_METADATA_TASK && !name.contains("Test", ignoreCase = true)) {
                dependsOn(KSP_COMMON_METADATA_TASK)
            }
        }
    }
}
