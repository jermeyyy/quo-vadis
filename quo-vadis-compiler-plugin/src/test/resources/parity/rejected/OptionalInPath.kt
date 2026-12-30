package rejected.optionalInPath

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

@Destination(route = "optional/{id}") data class A(@Argument(optional = true) val id: String = "") : NavDestination
