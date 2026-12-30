package app.links

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

enum class Sort { Name, Price }

@Destination(route = "home") data object Home : NavDestination
@Destination(route = "object") object PlainObject : NavDestination { override fun toString() = "PlainObject" }

@Destination(route = "shop/{shop}/item/{id}")
data class Item(@Argument val shop: String, @Argument val id: Int) : NavDestination

@Destination(route = "shop/{shop}/item/new") data class NewItem(val shop: String) : NavDestination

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

@Destination(route = "book?page={page}")
data class Book(
    @Argument(optional = true) val page: Int = 1,
    @Argument(optional = true) val title: String = "Page $page"
) : NavDestination

@Destination(route = "nullable?x={x}") data class NullableArgument(val x: String?, val y: Int?) : NavDestination
@Destination(route = "constant?kind=a&x={x}") data class Constant(val x: String) : NavDestination
@Destination(route = "renamed/{id}") data class Renamed(@Argument(key = "id") val itemId: String) : NavDestination
@Destination(route = "unused/{id}") data object Unused : NavDestination
@Destination(route = "unusedQuery?x={id}") data object UnusedQuery : NavDestination
@Destination(route = "noArguments") class NoArguments : NavDestination { override fun toString() = "NoArguments" }
@Destination data object NoRoute : NavDestination
