package rejected.paneWithoutItems

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

@Pane(name = "p") sealed class P : NavDestination {
    @Destination data object A : P()
}
