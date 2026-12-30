package app.links

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

@Destination(route = "class/{id}")
class PlainClass(@Argument val id: Int) : NavDestination { override fun toString() = "PlainClass(id=$id)" }
