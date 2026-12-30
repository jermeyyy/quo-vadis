package uncompilable.parameterNotInRoute

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

@Destination(route = "missingParameter") data class A(val id: String) : NavDestination
