package rejected.classArgumentNotInRoute

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

@Destination(route = "missingClassArgument") class A(@Argument val id: String) : NavDestination
