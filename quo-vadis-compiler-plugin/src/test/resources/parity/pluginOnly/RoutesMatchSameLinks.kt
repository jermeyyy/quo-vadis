package pluginOnly.routesMatchSameLinks

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

@Destination(route = "same/{id}") data class A(val id: String) : NavDestination
@Destination(route = "same/{name}?x={x}") data class B(val name: String, val x: String?) : NavDestination
