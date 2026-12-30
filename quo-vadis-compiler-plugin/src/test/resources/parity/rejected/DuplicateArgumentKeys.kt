package rejected.duplicateArgumentKeys

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

@Destination data class A(@Argument(key = "k") val a: Int, @Argument(key = "k") val b: Int) : NavDestination
