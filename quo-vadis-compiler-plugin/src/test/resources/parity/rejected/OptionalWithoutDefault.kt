package rejected.optionalWithoutDefault

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

@Destination data class A(@Argument(optional = true) val id: String) : NavDestination
