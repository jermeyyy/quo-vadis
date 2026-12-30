package rejected.stackNotSealed

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

@Stack(name = "s", startDestination = Unit::class) abstract class S : NavDestination
@Destination data object A : S()
