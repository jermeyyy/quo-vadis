package com.jermey.quo.vadis.compiler

import com.jermey.quo.vadis.core.codegen.GeneratedNavigationConfig
import com.jermey.quo.vadis.core.navigation.config.withDependencies
import com.tschuchort.compiletesting.JvmCompilationResult
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import java.net.URLClassLoader

private fun module(name: String, vararg dependencies: JvmCompilationResult): JvmCompilationResult =
    compileSuccessfully(
        """
        package ${name.lowercase()}

        import com.jermey.quo.vadis.annotations.Destination
        import com.jermey.quo.vadis.core.navigation.destination.NavDestination

        @Destination(route = "${name.lowercase()}")
        data object ${name}Destination : NavDestination
        """,
        modulePrefix = name,
        dependencies = dependencies.toList()
    )

/** Loads the config of the last of [modules] with all of them on the runtime classpath, and lists its routes. */
private fun routesOf(vararg modules: JvmCompilationResult, prefix: String): List<String> {
    val urls = modules.map { it.outputDirectory.toURI().toURL() }.toTypedArray()
    return URLClassLoader(urls, GeneratedNavigationConfig::class.java.classLoader).use { loader ->
        val config = loader.loadClass("${GeneratedNames.PACKAGE}.${prefix}NavigationConfig")
        val instance = config.getField("INSTANCE").get(null) as GeneratedNavigationConfig
        // Lists the routes with the highest priority first
        instance.withDependencies().deepLinkRegistry.getRegisteredPatterns()
    }
}

class DependenciesTest : FunSpec({

    test("a module without dependencies lists none") {
        val app = module("App")

        routesOf(app, prefix = "App") shouldContainExactly listOf("app")
    }

    test("configs are ordered by dependency, then by name") {
        val zebra = module("Zebra")
        val ant = module("Ant")
        val app = module("App", zebra, ant)

        routesOf(zebra, ant, app, prefix = "App") shouldContainExactly listOf("app", "zebra", "ant")
    }

    test("modules that the compiler can't see from the app are found through the ones between") {
        val indirect = module("Indirect")
        val feature = module("Feature", indirect)
        val app = module("App", feature)

        routesOf(indirect, feature, app, prefix = "App") shouldContainExactly listOf("app", "feature", "indirect")
    }

    test("other declarations in the generated package are ignored") {
        val library = compileSuccessfully(
            """
            package com.jermey.quo.vadis.generated

            import com.jermey.quo.vadis.core.navigation.config.NavigationConfig

            object UnrelatedNavigationConfig
            class ClassNavigationConfig : NavigationConfig by NavigationConfig.Empty
            object Other : NavigationConfig by NavigationConfig.Empty
            """,
            modulePrefix = "Library"
        )
        val app = module("App", library)

        // Only the library's own config, which is empty
        (routesOf(library, app, prefix = "App") - "app").shouldBeEmpty()
    }
})
