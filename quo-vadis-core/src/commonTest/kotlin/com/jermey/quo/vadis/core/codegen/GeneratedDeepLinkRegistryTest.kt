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

private enum class Sort { Name, Price }

private data class Search(val query: String, val page: Int?, val sort: Sort?) : NavDestination

private data object Unrouted : NavDestination

/** Its route has a parameter that it doesn't receive. */
private data object Child : NavDestination

private object Links : GeneratedDeepLinkRegistry() {
    override fun configure(routes: GeneratedRoutes) {
        routes.add("home")
        routes.add("shop/{shop}/item/{id}?tab={tab}")
        routes.add("search?q={query}&page={page}&sort={sort}")
        routes.add("shop/{shop}/info")
    }

    override fun createDestination(routeIndex: Int, params: GeneratedRouteParams): NavDestination? = when (routeIndex) {
        0 -> Home
        1 -> Item(params.required(params.string("shop")), params.required(params.string("id")), params.string("tab"))
        2 -> Search(
            params.required(params.string("query")),
            params.int("page"),
            params.enum("sort", Sort.entries.toTypedArray())
        )
        3 -> Child
        else -> null
    }

    override fun createPath(destination: NavDestination): String? = when (destination) {
        Home -> "home"
        is Item -> fillRoute("shop/{shop}/item/{id}?tab={tab}", destination.shop, destination.id, destination.tab)
        is Search ->
            fillRoute("search?q={query}&page={page}&sort={sort}", destination.query, destination.page, destination.sort)
        Child -> fillRoute("shop/{shop}/info", null)
        else -> null
    }
}

private data class User(val id: Int) : NavDestination
private data class Named(val name: String) : NavDestination

/** Routes that match the same paths, with the least specific one first. */
private object Overlapping : GeneratedDeepLinkRegistry() {
    override fun configure(routes: GeneratedRoutes) {
        routes.add("user/{id}")
        routes.add("{kind}/{name}")
        routes.add("user/me")
    }

    override fun createDestination(routeIndex: Int, params: GeneratedRouteParams): NavDestination? = when (routeIndex) {
        0 -> User(params.required(params.int("id")))
        1 -> Named(params.required(params.string("name")))
        2 -> Home
        else -> null
    }

    override fun createPath(destination: NavDestination): String? = null
}

class GeneratedDeepLinkRegistryTest : FunSpec({

    test("literal segments win over parameters") {
        Overlapping.resolve("app://user/me") shouldBe Home
        Overlapping.resolve("app://user/7") shouldBe User(7)
    }

    test("a route with an invalid value is skipped") {
        Overlapping.resolve("app://user/anna") shouldBe Named("anna")
    }

    test("route patterns keep their declaration order") {
        Overlapping.getRegisteredPatterns() shouldBe listOf("user/{id}", "{kind}/{name}", "user/me")
    }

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

    test("maps query names to placeholders and converts types") {
        Links.resolve("app://search?q=shoes&page=2&sort=Price") shouldBe Search("shoes", 2, Sort.Price)
        Links.resolve("app://search?q=shoes&page=x&sort=y") shouldBe Search("shoes", null, null)
    }

    test("rejects a link without a required parameter") {
        Links.resolve("app://search?page=2").shouldBeNull()
        Links.handleDeepLink("app://search") shouldBe DeepLinkResult.NotMatched
    }

    test("leaves query parameters without a value out of URIs") {
        Links.createUri(Search("shoes", null, Sort.Name), "app") shouldBe "app://search?q=shoes&sort=Name"
        Links.createUri(Item("a", "42", "reviews"), "app") shouldBe "app://shop/a/item/42?tab=reviews"
    }

    test("creates URIs") {
        Links.createUri(Item("a", "42", null), "app") shouldBe "app://shop/a/item/42"
        Links.createUri(Unrouted, "app").shouldBeNull()
    }

    test("encodes values in URIs") {
        Links.createUri(Item("a/b", "50%", "x&y=z"), "app") shouldBe "app://shop/a%2Fb/item/50%25?tab=x%26y%3Dz"
    }

    test("values with special characters survive a round trip") {
        val special = "a/b?c&d=e%2F #+ż \uD83D\uDE80"
        listOf(Item(special, special, special), Search(special, 1, null)).forEach { destination ->
            Links.resolve(checkNotNull(Links.createUri(destination, "app"))) shouldBe destination
        }
    }

    test("creates no URI without all path parameters") {
        Links.resolve("app://shop/a/info") shouldBe Child
        Links.createUri(Child, "app").shouldBeNull()
    }

    test("handle navigates only when a route matches") {
        val navigator = FakeNavigator()
        Links.handle("app://nope", navigator) shouldBe false
        Links.handle("app://home", navigator) shouldBe true
        navigator.currentDestination.value shouldBe Home
    }

    test("lists route patterns in declaration order") {
        Links.getRegisteredPatterns() shouldBe listOf(
            "home",
            "shop/{shop}/item/{id}?tab={tab}",
            "search?q={query}&page={page}&sort={sort}",
            "shop/{shop}/info"
        )
    }
})
