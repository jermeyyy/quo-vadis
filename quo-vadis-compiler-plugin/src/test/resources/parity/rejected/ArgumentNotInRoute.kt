package rejected.argumentNotInRoute

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

@Destination(route = "missingArgument") data class A(@Argument val id: String) : NavDestination
