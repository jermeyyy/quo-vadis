@file:OptIn(InternalQuoVadisApi::class)

package com.jermey.quo.vadis.core.navigation.config

import com.jermey.quo.vadis.core.InternalQuoVadisApi
import com.jermey.quo.vadis.core.dsl.navigationConfig
import com.jermey.quo.vadis.core.navigation.destination.NavDestination
import com.jermey.quo.vadis.core.navigation.internal.config.CompositeNavigationConfig
import com.jermey.quo.vadis.core.registry.DeepLinkRegistry
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeSameInstanceAs

private data class Opened(val module: String) : NavDestination

/** A config like the generated ones, with the deep links `shared` and [name]. */
private class ModuleConfig(
    val name: String,
    private val base: NavigationConfig = navigationConfig { }
) : NavigationConfig by base {

    override var dependencies: List<NavigationConfig> = emptyList()

    override val deepLinkRegistry: DeepLinkRegistry = object : DeepLinkRegistry by DeepLinkRegistry.Empty {
        override fun resolve(uri: String): NavDestination? =
            Opened(name).takeIf { uri == "app://shared" || uri == "app://$name" }
    }

    override fun plus(other: NavigationConfig): NavigationConfig = CompositeNavigationConfig(this, other)
}

private fun module(name: String, vararg dependencies: NavigationConfig) =
    ModuleConfig(name).apply { this.dependencies = dependencies.toList() }

/** Names of the combined modules, from the lowest to the highest priority. */
private fun NavigationConfig.modules(): List<String> = when (this) {
    is CompositeNavigationConfig -> primary.modules() + secondary.modules()
    is ModuleConfig -> listOf(name)
    else -> listOf("other")
}

class WithDependenciesTest : FunSpec({

    test("a config without dependencies is returned unchanged") {
        val app = module("app")

        app.withDependencies() shouldBeSameInstanceAs app
        NavigationConfig.Empty.withDependencies() shouldBeSameInstanceAs NavigationConfig.Empty
    }

    test("direct and indirect dependencies are included") {
        val config = module("app", module("feature", module("api"))).withDependencies()

        config.deepLinkRegistry.resolve("app://api") shouldBe Opened("api")
        config.deepLinkRegistry.resolve("app://feature") shouldBe Opened("feature")
        config.deepLinkRegistry.resolve("app://app") shouldBe Opened("app")
    }

    test("a module comes after its dependencies, and siblings keep their order") {
        val config = module("app", module("a", module("z")), module("b")).withDependencies()

        config.modules() shouldContainExactly listOf("z", "a", "b", "app")
        config.deepLinkRegistry.resolve("app://shared") shouldBe Opened("app")
    }

    test("a module that is reached twice is included once, before all that depend on it") {
        val api = module("api")
        val config = module("app", module("a", api), api, module("b", api)).withDependencies()

        config.modules() shouldContainExactly listOf("api", "a", "b", "app")
    }

    test("a cycle ends") {
        val first = module("first")
        val second = module("second", first)
        first.dependencies = listOf(second)

        first.withDependencies().modules() shouldContainExactly listOf("second", "first")
    }

    test("configs that are already combined keep their order and aren't added again") {
        val api = module("api")
        val feature = module("feature", api, module("other"))

        (feature + api).withDependencies().modules() shouldContainExactly listOf("other", "feature", "api")
    }

    test("hand-written configs can be added afterwards") {
        val config = module("app", module("feature")).withDependencies() + module("dynamic")

        config.modules() shouldContainExactly listOf("feature", "app", "dynamic")
    }
})
