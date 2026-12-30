import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    `kotlin-dsl`
    alias(libs.plugins.maven.publish)
}

group = "io.github.jermeyyy"
version = project.findProperty("VERSION_NAME") as String? ?: "0.0.1-SNAPSHOT"

java {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_11)
    }
}

// Helper to convert plugin notation to dependency
fun Provider<PluginDependency>.toDep() = map {
    "${it.pluginId}:${it.pluginId}.gradle.plugin:${it.version}"
}

dependencies {
    compileOnly(libs.plugins.ksp.toDep())
    compileOnly(libs.plugins.kotlin.multiplatform.toDep())

    testImplementation(libs.plugins.ksp.toDep())
    testImplementation(libs.plugins.kotlin.multiplatform.toDep())
    testImplementation(libs.kotest.framework.engine)
    testImplementation(libs.kotest.assertions.core)
    testImplementation(libs.kotest.runner.junit5)
}

tasks.test {
    useJUnitPlatform()
}

gradlePlugin {
    plugins {
        create("quoVadis") {
            id = "io.github.jermeyyy.quo-vadis"
            implementationClass = "com.jermey.quo.vadis.gradle.QuoVadisPlugin"
            displayName = "Quo Vadis Navigation Plugin"
            description = "Gradle plugin that sets up code generation for the Quo Vadis navigation library"
        }
    }
}

// Generate BuildConfig with the plugin version and the only Kotlin version that the compiler plugin supports
val generateBuildConfig = tasks.register("generateBuildConfig") {
    val outputDir = layout.buildDirectory.dir("generated/source/buildConfig")
    outputs.dir(outputDir)
    
    val pluginVersion = project.version.toString()
    inputs.property("version", pluginVersion)
    val kotlinVersion = libs.versions.kotlin.get()
    inputs.property("kotlinVersion", kotlinVersion)
    
    doLast {
        val file = outputDir.get().file("com/jermey/quo/vadis/gradle/BuildConfig.kt").asFile
        file.parentFile.mkdirs()
        file.writeText(
            """
            |package com.jermey.quo.vadis.gradle
            |
            |internal object BuildConfig {
            |    const val VERSION = "$pluginVersion"
            |    const val KOTLIN_VERSION = "$kotlinVersion"
            |}
            """.trimMargin()
        )
    }
}

sourceSets.main {
    kotlin.srcDir(generateBuildConfig)
}

tasks.named("compileKotlin") {
    dependsOn(generateBuildConfig)
}

mavenPublishing {
    publishToMavenCentral()
    signAllPublications()
    
    coordinates(
        groupId = "io.github.jermeyyy",
        artifactId = "quo-vadis-gradle-plugin",
        version = version.toString()
    )
    
    pom {
        name.set("Quo Vadis Gradle Plugin")
        description.set("Gradle plugin that sets up code generation for the Quo Vadis navigation library")
        inceptionYear.set("2025")
        url.set("https://github.com/jermeyyy/quo-vadis")
        
        licenses {
            license {
                name.set("MIT License")
                url.set("https://opensource.org/licenses/MIT")
            }
        }
        
        developers {
            developer {
                id.set("jermeyyy")
                name.set("Jermey")
            }
        }
        
        scm {
            url.set("https://github.com/jermeyyy/quo-vadis")
            connection.set("scm:git:git://github.com/jermeyyy/quo-vadis.git")
            developerConnection.set("scm:git:ssh://git@github.com/jermeyyy/quo-vadis.git")
        }
    }
}
