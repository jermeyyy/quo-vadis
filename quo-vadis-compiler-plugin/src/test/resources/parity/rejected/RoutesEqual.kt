package rejected.routesEqual

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

@Destination(route = "equal/{id}") data class A(val id: String) : NavDestination
@Destination(route = "equal/{id}") data class B(val id: String) : NavDestination
