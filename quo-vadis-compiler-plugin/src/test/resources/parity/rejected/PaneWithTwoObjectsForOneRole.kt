package rejected.paneWithTwoObjectsForOneRole

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

@Pane(name = "p") sealed class P : NavDestination {
    @PaneItem(role = PaneRole.PRIMARY) @Destination data object A : P()
    @PaneItem(role = PaneRole.PRIMARY) @Destination object B : P()
}
