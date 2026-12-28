package com.jermey.quo.vadis.compiler

import com.jermey.quo.vadis.core.navigation.destination.NavDestination
import com.tschuchort.compiletesting.JvmCompilationResult
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private const val APP = """
package app

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

enum class Sort { Name, Price }

@Destination(route = "home") data object Home : NavDestination

@Destination(route = "shop/{shop}/item/{id}")
data class Item(@Argument val shop: String, @Argument val id: Int) : NavDestination

@Destination(route = "search?q={query}&page={page}&sort={sort}")
data class Search(
    @Argument(key = "query") val text: String,
    @Argument(optional = true) val page: Int = 1,
    @Argument(optional = true) val sort: Sort = Sort.Name,
    val note: String? = "default"
) : NavDestination

@Destination(route = "types/{l}/{f}/{d}/{b}/{e}")
data class Types(
    @Argument val l: Long,
    @Argument val f: Float,
    @Argument val d: Double,
    @Argument val b: Boolean,
    @Argument val e: Sort,
    @Argument(optional = true) val n: Int? = null
) : NavDestination

@Destination data object NoRoute : NavDestination
"""

private fun JvmCompilationResult.open(uri: String) = deepLinkHandler.resolve(uri)?.toString()

private fun JvmCompilationResult.roundTrip(uri: String) =
    deepLinkHandler.createUri(checkNotNull(deepLinkHandler.resolve(uri)), "app")

class DeepLinksTest : FunSpec({

    val app by lazy { compileSuccessfully(APP) }

    test("opens an object") {
        app.open("app://home") shouldBe "Home"
    }

    test("fills path arguments and converts their types") {
        app.open("app://shop/a/item/42") shouldBe "Item(shop=a, id=42)"
        app.open("app://types/1/1.5/2.5/true/Price") shouldBe "Types(l=1, f=1.5, d=2.5, b=true, e=Price, n=null)"
        app.open("app://types/1/1.5/2.5/true/Price?n=3") shouldBe "Types(l=1, f=1.5, d=2.5, b=true, e=Price, n=3)"
    }

    test("fills query arguments, or keeps their defaults") {
        app.open("app://search?q=shoes&page=2&sort=Price") shouldBe
            "Search(text=shoes, page=2, sort=Price, note=default)"
        app.open("app://search?q=shoes&sort=Price") shouldBe "Search(text=shoes, page=1, sort=Price, note=default)"
        app.open("app://search?q=shoes") shouldBe "Search(text=shoes, page=1, sort=Name, note=default)"
    }

    test("ignores values for parameters that are neither in the route nor annotated") {
        app.open("app://search?q=shoes&note=x") shouldBe "Search(text=shoes, page=1, sort=Name, note=default)"
    }

    test("rejects missing or invalid required arguments") {
        app.open("app://search") shouldBe null
        app.open("app://shop/a/item/x") shouldBe null
    }

    test("creates URIs that open the same destination") {
        app.roundTrip("app://home") shouldBe "app://home"
        app.roundTrip("app://shop/a/item/42") shouldBe "app://shop/a/item/42"
        app.roundTrip("app://search?q=shoes&page=2&sort=Price") shouldBe "app://search?q=shoes&page=2&sort=Price"
        app.deepLinkHandler.createUri(app.objectInstance("app.NoRoute") as NavDestination, "app") shouldBe null
    }

    test("lists the routes in source order") {
        app.deepLinkHandler.getRegisteredPatterns() shouldBe listOf(
            "home",
            "shop/{shop}/item/{id}",
            "search?q={query}&page={page}&sort={sort}",
            "types/{l}/{f}/{d}/{b}/{e}"
        )
    }
})
