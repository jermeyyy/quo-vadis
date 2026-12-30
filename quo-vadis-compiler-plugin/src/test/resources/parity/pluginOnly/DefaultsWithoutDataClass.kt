package pluginOnly.defaultsWithoutDataClass

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

@Destination(route = "defaults?b={b}") class A(val b: Int = 1) : NavDestination
