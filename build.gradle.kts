import dev.detekt.gradle.report.ReportMergeTask

plugins {
    // this is necessary to avoid the plugins to be loaded multiple times
    // in each subproject's classloader
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.androidLibrary) apply false
    alias(libs.plugins.compose.multiplatform) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.android.kotlin.multiplatform.library) apply false
    alias(libs.plugins.android.lint) apply false
    alias(libs.plugins.detekt)
    alias(libs.plugins.dokka)
    alias(libs.plugins.kover)
    alias(libs.plugins.maven.publish) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.kotest) apply false
}

// Apply Dokka to library subprojects for multi-module documentation
subprojects {
    if (project.name in listOf("quo-vadis-core", "quo-vadis-annotations", "quo-vadis-ksp")) {
        apply(plugin = "org.jetbrains.dokka")
    }
}

// Configure Dokka for multi-module aggregation
dokka {
    moduleName.set("Quo Vadis Navigation Library")
    
    dokkaPublications.html {
        outputDirectory.set(layout.buildDirectory.dir("dokka/html"))
    }
}

// Aggregate documentation from library subprojects
dependencies {
    dokka(projects.quoVadisCore)
    dokka(projects.quoVadisAnnotations)
    dokka(projects.quoVadisKsp)
    dokka(projects.quoVadisCoreFlowMvi)
}

// Kover merged coverage reporting
dependencies {
    kover(projects.quoVadisCore)
    kover(projects.quoVadisKsp)
    kover(projects.quoVadisCompilerPlugin)
    kover(projects.quoVadisCoreFlowMvi)
}

// Merged SARIF report for GitHub Code Scanning
val detektReportMerge = tasks.register<ReportMergeTask>("detektReportMerge") {
    output.set(rootProject.layout.buildDirectory.file("reports/detekt/merge.sarif"))
}

allprojects {
    // Skip detekt for gradle plugin module and androidApp to avoid conflicts
    if (project.name !in listOf("quo-vadis-gradle-plugin", "androidApp")) {
        plugins.apply(rootProject.libs.plugins.detekt.get().pluginId)

        afterEvaluate {

            detekt {
                config.setFrom(rootProject.file("config/detekt/detekt.yml"))
                baseline = file("detekt-baseline.xml")
                autoCorrect = true
                parallel = true
                buildUponDefaultConfig = true
                basePath.set(rootProject.projectDir)
                source = fileTree("src").apply {
                    include("**/*.kt")
                    include("**/*.kts")
                    exclude("**/build/**")
                    // Sources that tests compile, many of them with deliberate mistakes
                    exclude("test/resources/**")
                }
            }

            tasks.withType<dev.detekt.gradle.Detekt>().configureEach {
                reports {
                    html.required.set(true)
                    sarif.required.set(true)
                    checkstyle.required.set(true)
                }
                // Exclude generated sources (KSP, Compose resources) from detekt analysis
                exclude { it.file.path.contains("/build/") }
                // Ensure KSP runs before detekt when the project uses KSP
                if (project.tasks.findByName("kspCommonMainKotlinMetadata") != null) {
                    dependsOn("kspCommonMainKotlinMetadata")
                }
            }

            detektReportMerge {
                // Only include source set tasks + lifecycle detekt task (which use baselines correctly).
                // Type resolution tasks (detektMainAndroid, detektMainDesktop, etc.) find additional
                // issues not covered by the baselines generated via `detektBaseline`.
                input.from(
                    tasks.withType<dev.detekt.gradle.Detekt>()
                        .matching { it.name == "detekt" || it.name.endsWith("SourceSet") }
                        .map { it.reports.sarif.outputLocation }
                )
            }
        }
    }
}

kover {
    reports {
        filters {
            excludes {
                classes(
                    "*.generated.*",
                    "*.BuildConfig",
                    "*.Companion",
                    "*Test*",
                    "*Fake*",
                )
                annotatedBy("androidx.compose.runtime.Composable")
            }
        }
        total {
            xml {
                onCheck = false
                xmlFile = layout.buildDirectory.file("reports/kover/report.xml")
            }
            html {
                onCheck = false
                htmlDir = layout.buildDirectory.dir("reports/kover/html")
            }
        }
        // Verification rules — uncomment when ready to enforce thresholds
        // verify {
        //     rule {
        //         minBound(50) // Minimum 50% line coverage
        //     }
        // }
    }
}
