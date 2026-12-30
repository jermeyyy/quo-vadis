package rejected.paneWithoutPrimary

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

@Pane(name = "p") sealed class P : NavDestination {
    @PaneItem(role = PaneRole.EXTRA) @Destination data object A : P()
}
