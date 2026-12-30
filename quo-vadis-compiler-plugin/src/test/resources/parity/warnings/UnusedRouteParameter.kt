package warnings.unusedRouteParameter

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

@Destination(route = "unused/{id}") data object A : NavDestination
