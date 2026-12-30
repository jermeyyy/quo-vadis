package rejected.argumentKeyNotInRoute

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

@Destination(route = "missingKey/{id}") data class A(@Argument(key = "itemId") val id: String) : NavDestination
