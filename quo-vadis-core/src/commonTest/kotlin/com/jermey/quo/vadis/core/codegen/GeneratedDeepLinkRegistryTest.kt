@file:OptIn(InternalQuoVadisApi::class)

package com.jermey.quo.vadis.core.codegen

import com.jermey.quo.vadis.core.InternalQuoVadisApi
import com.jermey.quo.vadis.core.navigation.FakeNavigator
import com.jermey.quo.vadis.core.navigation.destination.DeepLinkResult
import com.jermey.quo.vadis.core.navigation.destination.NavDestination
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe

private data object Home : NavDestination

private data class Item(val shop: String, val id: String, val tab: String?) : NavDestination

private data object Unrouted : NavDestination

private object Links : GeneratedDeepLinkRegistry() {
    override fun configure(routes: GeneratedRoutes) {
        routes.add("home")
        routes.add("shop/{shop}/item/{id}?tab={tab}")
    }

    override fun createDestination(routeIndex: Int, params: Map<String, String>): NavDestination? = when (routeIndex) {
        0 -> Home
        1 -> Item(params.getValue("shop"), params.getValue("id"), params["tab"])
        else -> null
    }

    override fun createPath(destination: NavDestination): String? = when (destination) {
        Home -> "home"
        is Item -> "shop/${destination.shop}/item/${destination.id}"
        else -> null
    }
}

class GeneratedDeepLinkRegistryTest : FunSpec({

    test("resolves a static route") {
        Links.resolve("app://home") shouldBe Home
        Links.handleDeepLink("app://home") shouldBe DeepLinkResult.Matched(Home)
    }

    test("resolves path parameters") {
        Links.resolve("app://shop/a.b/item/42") shouldBe Item("a.b", "42", null)
    }

    test("resolves optional query parameters") {
        Links.resolve("app://shop/a/item/42?tab=reviews") shouldBe Item("a", "42", "reviews")
    }

    test("path parameters win over query parameters with the same name") {
        Links.resolve("app://shop/a/item/42?id=7") shouldBe Item("a", "42", null)
    }

    test("rejects paths that only partly match") {
        Links.resolve("app://home/more").shouldBeNull()
        Links.resolve("app://shop/a/item").shouldBeNull()
        Links.canHandle("app://shop/a/item/1/2") shouldBe false
        Links.handleDeepLink("app://nope") shouldBe DeepLinkResult.NotMatched
    }

    test("creates URIs") {
        Links.createUri(Item("a", "42", null), "app") shouldBe "app://shop/a/item/42"
        Links.createUri(Unrouted, "app").shouldBeNull()
    }

    test("handle navigates only when a route matches") {
        val navigator = FakeNavigator()
        Links.handle("app://nope", navigator) shouldBe false
        Links.handle("app://home", navigator) shouldBe true
        navigator.currentDestination.value shouldBe Home
    }

    test("lists route patterns in declaration order") {
        Links.getRegisteredPatterns() shouldBe listOf("home", "shop/{shop}/item/{id}?tab={tab}")
    }
})
