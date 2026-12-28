package com.jermey.quo.vadis.gradle

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.ProjectConfigurationException
import org.gradle.api.internal.project.ProjectInternal
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.getByType
import org.gradle.testfixtures.ProjectBuilder
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.plugin.KotlinCompilation
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

private const val KMP = "org.jetbrains.kotlin.multiplatform"
private const val KSP = "com.google.devtools.ksp"

private fun project(vararg plugins: String, configure: QuoVadisExtension.() -> Unit = {}): Project {
    val project = ProjectBuilder.builder().withName("my-feature").build()
    plugins.forEach(project.pluginManager::apply)
    project.pluginManager.apply(QuoVadisPlugin::class.java)
    if (KMP in plugins) {
        project.extensions.configure<KotlinMultiplatformExtension> {
            jvm("desktop")
            iosArm64()
        }
    }
    project.extensions.getByType<QuoVadisExtension>().configure()
    return project
}

private fun Project.evaluated(): Project = also { (it as ProjectInternal).evaluate() }

private val Project.compilations: List<KotlinCompilation<*>>
    get() = extensions.getByType<KotlinMultiplatformExtension>().targets.flatMap { it.compilations }

private fun Project.kspDependencies(): List<String> =
    configurations.findByName("kspCommonMainMetadata")?.dependencies.orEmpty().map { it.name }

class QuoVadisPluginTest : FunSpec({

    val support = QuoVadisCompilerSupportPlugin()

    test("KSP is the default backend") {
        val project = project(KMP, KSP).evaluated()

        project.kspDependencies() shouldBe listOf("quo-vadis-ksp")
        project.compilations.filter(support::isApplicable).shouldBeEmpty()
    }

    test("the compiler backend works without KSP") {
        val project = project(KMP) { backend.set(QuoVadisBackend.COMPILER) }.evaluated()

        project.compilations.filter(support::isApplicable).map { "${it.target.name}/${it.name}" }
            .shouldContainExactlyInAnyOrder("desktop/main", "iosArm64/main", "metadata/commonMain")
    }

    test("the compiler backend doesn't configure an applied KSP plugin") {
        project(KMP, KSP) { backend.set(QuoVadisBackend.COMPILER) }.evaluated().kspDependencies().shouldBeEmpty()
    }

    test("the compiler backend turns off incremental compilation of main code only") {
        val project = project(KMP) { backend.set(QuoVadisBackend.COMPILER) }.evaluated()

        project.compilations.filter { it.target.name == "desktop" }.associate { compilation ->
            compilation.name to (compilation.compileTaskProvider.get() as KotlinCompile).incremental
        } shouldBe mapOf("main" to false, "test" to true)
    }

    test("the compiler plugin receives the module's settings") {
        val project = project(KMP) {
            backend.set(QuoVadisBackend.COMPILER)
            apiModule.set(true)
        }
        val main = project.compilations.first(support::isApplicable)

        support.applyToCompilation(main).get().associate { it.key to it.value } shouldBe
            mapOf("modulePrefix" to "MyFeature", "apiModule" to "true", "validation" to "true")
    }

    test("the KSP backend requires the KSP plugin") {
        val failure = shouldThrow<ProjectConfigurationException> { project(KMP).evaluated() }

        failure.cause?.message shouldContain "requires the KSP plugin"
    }

    test("both backends require the Kotlin Multiplatform plugin") {
        val failure = shouldThrow<ProjectConfigurationException> {
            project { backend.set(QuoVadisBackend.COMPILER) }.evaluated()
        }

        (failure.cause as GradleException).message shouldContain "requires the Kotlin Multiplatform plugin"
    }

    test("Android test compilations are recognized by their ending") {
        listOf("hostTest", "deviceTest", "debugUnitTest", "releaseAndroidTest", "debugTestFixtures", "test")
            .filterNot(::isAndroidTest).shouldBeEmpty()
        listOf("main", "debug", "latestRelease", "testingDebug").filter(::isAndroidTest).shouldBeEmpty()
    }
})
