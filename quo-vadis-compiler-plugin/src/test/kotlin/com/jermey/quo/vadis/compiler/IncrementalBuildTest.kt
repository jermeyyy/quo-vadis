@file:OptIn(InternalQuoVadisApi::class)

package com.jermey.quo.vadis.compiler

import com.jermey.quo.vadis.core.InternalQuoVadisApi
import io.kotest.core.spec.style.FunSpec
import io.kotest.engine.spec.tempdir
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain

/** A `@Stack` called [name] that has a destination with a screen for each of [routes]. */
private fun stack(name: String, vararg routes: String): String = buildString {
    appendLine("package app")
    appendLine("import androidx.compose.runtime.Composable")
    appendLine("import com.jermey.quo.vadis.annotations.*")
    appendLine("import com.jermey.quo.vadis.core.navigation.destination.NavDestination")
    appendLine("@Stack(name = \"$name\", startDestination = $name.D0::class)")
    appendLine("sealed class $name : NavDestination {")
    routes.forEachIndexed { index, route ->
        appendLine("    @Destination(route = \"$route\") data object D$index : $name()")
    }
    appendLine("}")
    routes.indices.forEach { appendLine("@Screen($name.D$it::class) @Composable fun ${name}Screen$it() = Unit") }
}

private fun GradleTestProject.shouldHaveRoutes(vararg routes: String) = withConfig { config ->
    config.deepLinkRegistry.getRegisteredPatterns() shouldContainExactlyInAnyOrder routes.toList()
    routes.filterNot { route ->
        val destination = checkNotNull(config.deepLinkRegistry.resolve("app://$route")) { "$route doesn't resolve" }
        config.screenRegistry.hasContent(destination)
    }.shouldBeEmpty()
}

/** Runs Gradle builds that change a project step by step. An incomplete config would still compile. */
class IncrementalBuildTest : FunSpec({

    fun project(incrementalCommonSources: Boolean = false) =
        GradleTestProject(tempdir(), incrementalCommonSources).apply {
            api("package api\nfun api() = 1")
            common("Common", stack("Common", "common"))
            common("CommonHelper", "package app\nclass CommonHelper")
            desktop("Desktop", stack("Desktop", "desktop"))
            desktop("DesktopHelper", "package app\nclass DesktopHelper")
            desktop("Unrelated", "package app\nclass Unrelated")
        }

    listOf(false, true).forEach { incrementalCommonSources ->
        val mode = if (incrementalCommonSources) "with incremental common sources" else "by default"

        test("the config stays complete when platform files change, $mode") {
            val project = project(incrementalCommonSources)
            project.build()
            project.shouldHaveRoutes("common", "desktop")

            project.desktop("DesktopHelper", "package app\nclass DesktopHelper { fun added() = 1 }")
            project.build()
            project.shouldHaveRoutes("common", "desktop")

            project.desktop("Desktop", stack("Desktop", "changed", "added"))
            project.build()
            project.shouldHaveRoutes("common", "changed", "added")

            project.desktop("Second", stack("Second", "second"))
            project.build()
            project.shouldHaveRoutes("common", "changed", "added", "second")

            project.deleteDesktop("Desktop")
            project.build()
            project.shouldHaveRoutes("common", "second")
        }

        test("the config stays complete when common files change, $mode") {
            val project = project(incrementalCommonSources)
            project.build()

            project.common("CommonHelper", "package app\nclass CommonHelper { fun added() = 1 }")
            project.build()
            project.shouldHaveRoutes("common", "desktop")

            project.common("Common", stack("Common", "changed", "added"))
            project.build()
            project.shouldHaveRoutes("changed", "added", "desktop")

            project.common("Second", stack("Second", "second"))
            project.build()
            project.shouldHaveRoutes("changed", "added", "desktop", "second")

            project.deleteCommon("Common")
            project.build()
            project.shouldHaveRoutes("desktop", "second")
        }
    }

    test("a failed build doesn't lose destinations") {
        val project = project(incrementalCommonSources = true)
        project.build()

        project.desktop("Second", stack("Second", "desktop"))
        project.buildAndFail().output shouldContain "matches the same links as"

        project.desktop("Second", stack("Second", "second"))
        project.build()
        project.shouldHaveRoutes("common", "desktop", "second")
    }

    test("a module with annotations only in platform source sets compiles just the affected files") {
        val project = project()
        project.deleteCommon("Common")
        project.build()

        project.recompiled("app.Desktop", "app.DesktopHelper", "app.Unrelated", "app.CommonHelper") {
            project.desktop("DesktopHelper", "package app\nclass DesktopHelper { fun added() = 1 }")
            project.build()
        } shouldBe setOf("app.Desktop", "app.DesktopHelper")
        project.shouldHaveRoutes("desktop")
    }

    test("incremental common sources compile just the affected files") {
        val project = project(incrementalCommonSources = true)
        project.build()

        project.recompiled("app.Common", "app.Desktop", "app.CommonHelper", "app.DesktopHelper", "app.Unrelated") {
            project.common("CommonHelper", "package app\nclass CommonHelper { fun added() = 1 }")
            project.build()
        } shouldBe setOf("app.Common", "app.Desktop", "app.CommonHelper")
        project.shouldHaveRoutes("common", "desktop")
    }

    test("an unrelated change in a dependency compiles nothing") {
        val project = project()
        project.build()

        project.recompiled("app.Common", "app.Desktop", "app.Unrelated") {
            project.api("package api\nfun api() = 1\nfun added() = 1")
            project.build()
        }.shouldBeEmpty()
        project.shouldHaveRoutes("common", "desktop")
    }

    test("configs that appear or disappear in a dependency are picked up") {
        val project = project(incrementalCommonSources = true)
        fun dependencies() = project.withConfig { config -> config.dependencies.map { it::class.simpleName } }
        project.build()
        dependencies().shouldBeEmpty()

        project.api(
            """
            package com.jermey.quo.vadis.generated

            import com.jermey.quo.vadis.core.navigation.config.NavigationConfig

            object ApiNavigationConfig : NavigationConfig by NavigationConfig.Empty
            """
        )
        project.build()
        dependencies() shouldBe listOf("ApiNavigationConfig")

        project.api("package api\nfun api() = 1")
        project.build()
        dependencies().shouldBeEmpty()
    }

    listOf(false, true).forEach { incrementalCommonSources ->
        val mode = if (incrementalCommonSources) "with incremental common sources" else "by default"

        test("changes in a dependency that the config uses are picked up, $mode") {
            fun api(tabsName: String, transitionProperty: String) =
                """
                package api

                import com.jermey.quo.vadis.annotations.Tabs
                import com.jermey.quo.vadis.core.compose.transition.NavTransition
                import com.jermey.quo.vadis.core.navigation.destination.NavDestination

                @Tabs(name = "$tabsName")
                object Parent : NavDestination

                open class BaseTransition { val $transitionProperty: NavTransition = NavTransition.Fade }
                class CustomTransition : BaseTransition()
                """

            val project = project(incrementalCommonSources)
            project.api(api(tabsName = "before", transitionProperty = "transition"))
            project.desktop(
                "Tab",
                """
                package app

                import androidx.compose.runtime.Composable
                import com.jermey.quo.vadis.annotations.*
                import com.jermey.quo.vadis.core.navigation.destination.NavDestination

                @TabItem(parent = api.Parent::class)
                @Destination(route = "tab")
                @Transition(type = TransitionType.Custom, customTransition = api.CustomTransition::class)
                data object Tab : NavDestination

                @Screen(Tab::class) @Composable fun TabScreen() = Unit
                """
            )
            fun tabScope() = project.withConfig { config ->
                config.scopeRegistry.getScopeKey(checkNotNull(config.deepLinkRegistry.resolve("app://tab")))?.value
            }
            project.build()
            tabScope() shouldBe "before"

            project.api(api(tabsName = "after", transitionProperty = "transition"))
            project.build()
            tabScope() shouldBe "after"

            project.api(api(tabsName = "after", transitionProperty = "renamed"))
            project.buildAndFail().output shouldContain "has no usable customTransition class"
        }
    }
})
