package rejected.stackStartElsewhere

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

@Destination data object Elsewhere : NavDestination
@Stack(name = "s", startDestination = Elsewhere::class) sealed class S : NavDestination {
    @Destination data object A : S()
}
