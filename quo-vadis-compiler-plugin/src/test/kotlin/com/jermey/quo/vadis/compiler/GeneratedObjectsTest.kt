package com.jermey.quo.vadis.compiler

import com.jermey.quo.vadis.core.navigation.destination.NavDestination
import com.tschuchort.compiletesting.KotlinCompilation
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeSameInstanceAs

private data object Unknown : NavDestination

class GeneratedObjectsTest : FunSpec({

    test("a module without annotations gets an empty config and handler") {
        val result = compileSuccessfully("package app")

        result.navigationConfig.roots.shouldBeEmpty()
        result.navigationConfig.screenRegistry.hasContent(Unknown) shouldBe false
        result.navigationConfig.buildNavNode(Unknown::class, null, null).shouldBeNull()
        result.navigationConfig.deepLinkRegistry shouldBeSameInstanceAs result.deepLinkHandler
        result.deepLinkHandler.getRegisteredPatterns().shouldBeEmpty()
        result.deepLinkHandler.createUri(Unknown, "app").shouldBeNull()
    }

    test("user code can refer to the generated objects without opting in") {
        val result = compileSuccessfully(
            """
            package app

            import com.jermey.quo.vadis.core.navigation.config.NavigationConfig
            import com.jermey.quo.vadis.generated.TestDeepLinkHandler
            import com.jermey.quo.vadis.generated.TestNavigationConfig

            object App {
                val config: NavigationConfig = TestNavigationConfig + TestNavigationConfig
                val roots = TestNavigationConfig.roots
                val links = TestDeepLinkHandler.handleDeepLink("app://home")
            }
            """
        )

        result.objectInstance("app.App")
    }

    test("generated members are not visible to user code") {
        val result = compile(
            """
            package app

            import com.jermey.quo.vadis.core.navigation.destination.NavDestination
            import com.jermey.quo.vadis.generated.TestNavigationConfig

            fun check(destination: NavDestination) = TestNavigationConfig.hasScreen(destination)
            """
        )

        result.exitCode shouldBe KotlinCompilation.ExitCode.COMPILATION_ERROR
        result.messages shouldContain "hasScreen"
    }
})
