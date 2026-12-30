package com.jermey.quo.vadis.compiler

import com.jermey.quo.vadis.core.codegen.GeneratedNavigationConfig
import com.jermey.quo.vadis.core.navigation.config.NavigationConfig
import org.gradle.testkit.runner.GradleRunner
import java.io.File
import java.net.URLClassLoader

/** A Gradle build in [root] that can use the Quo Vadis Gradle plugin, the compiler plugin and quo-vadis-ksp. */
internal abstract class GradleTestBuild(protected val root: File) {

    init {
        val libraries = testClasspath.filter { file -> TOOLS.none(file.name::startsWith) }
        write(LIBRARIES, libraries.joinToString("\n"))
        installCompilerPlugin()
        write("gradle.properties", "kotlin.compiler.execution.strategy=in-process\norg.gradle.jvmargs=-Xmx1g")
    }

    protected fun writeSettings(vararg modules: String) {
        modules.forEach { root.resolve(it).mkdirs() }
        write(
            "settings.gradle.kts",
            """
            dependencyResolutionManagement {
                repositories {
                    maven(uri("repository"))
                    mavenCentral()
                    google()
                }
            }
            include(${modules.joinToString { "\"$it\"" }})
            """
        )
    }

    protected fun runner(vararg arguments: String): GradleRunner = GradleRunner.create()
        .withProjectDir(root)
        .withGradleInstallation(File(property("gradleHome")))
        .withTestKitDir(File(property("testKitDir")))
        .withArguments(*arguments)

    protected fun write(path: String, content: String) = root.resolve(path).run {
        parentFile.mkdirs()
        writeText(content.trimIndent())
    }

    /** The Gradle plugin adds the compiler plugin with its own version, so it must be in a Maven repository. */
    private fun installCompilerPlugin() {
        val version = URLClassLoader(gradlePluginClasses.map { it.toURI().toURL() }.toTypedArray(), null).use {
            it.loadClass("com.jermey.quo.vadis.gradle.BuildConfig").getField("VERSION").get(null)
        }
        val artifact = "quo-vadis-compiler-plugin"
        val directory = "repository/io/github/jermeyyy/$artifact/$version"
        write(
            "$directory/$artifact-$version.pom",
            """
            <project>
                <modelVersion>4.0.0</modelVersion>
                <groupId>io.github.jermeyyy</groupId>
                <artifactId>$artifact</artifactId>
                <version>$version</version>
            </project>
            """
        )
        File(property("compilerPluginJar")).copyTo(root.resolve("$directory/$artifact-$version.jar"))
    }

    protected companion object {
        /** File with the paths of the libraries that the modules need, one on each line. */
        const val LIBRARIES = "libraries.txt"

        /** Libraries of the tests themselves, which the modules don't need. */
        private val TOOLS =
            listOf("kotlin-compiler", "kotlin-compose-compiler", "kotest", "junit", "gradle", "byte-buddy")

        private val gradlePluginClasses = property("gradlePluginClasses").split(File.pathSeparator).map(::File)
        private val testClasspath = System.getProperty("java.class.path").split(File.pathSeparator).map(::File)
            .filter { it.extension == "jar" }

        /** Block for the root build script that makes the Gradle plugins available. */
        val buildscript = """
            buildscript {
                repositories {
                    mavenCentral()
                    google()
                }
                dependencies {
                    classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:${property("kotlinVersion")}")
                    classpath("org.jetbrains.kotlin:compose-compiler-gradle-plugin:${property("kotlinVersion")}")
                    classpath("com.google.devtools.ksp:symbol-processing-gradle-plugin:${property("kspVersion")}")
                    classpath(files(${gradlePluginClasses.joinToString { "\"${it.invariantSeparatorsPath}\"" }}))
                }
            }
        """.trimIndent()

        fun property(name: String): String = checkNotNull(System.getProperty("quoVadis.test.$name"))
    }
}

/** Calls [block] with a class loader for the compiled classes in [directories]. */
internal fun <T> withClasses(directories: List<File>, block: (ClassLoader) -> T): T =
    URLClassLoader(
        directories.map { it.toURI().toURL() }.toTypedArray(),
        GeneratedNavigationConfig::class.java.classLoader
    ).use(block)

internal fun ClassLoader.navigationConfig(modulePrefix: String): NavigationConfig =
    objectInstance("${GeneratedNames.PACKAGE}.${modulePrefix}NavigationConfig") as NavigationConfig

/** Returns the instance of the compiled `object` called [className]. */
internal fun ClassLoader.objectInstance(className: String): Any = loadClass(className).getField("INSTANCE").get(null)

/** Calls [function] of `app.Renderer`, which is in the `parity` test resources. */
internal fun ClassLoader.render(function: String, argument: Any): String {
    val renderer = objectInstance("app.Renderer")
    return renderer.javaClass.methods.single { it.name == function }.invoke(renderer, argument) as String
}
