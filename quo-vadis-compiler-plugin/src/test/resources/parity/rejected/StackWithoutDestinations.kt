package rejected.stackWithoutDestinations

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

@Stack(name = "s", startDestination = Unit::class) sealed class S : NavDestination
