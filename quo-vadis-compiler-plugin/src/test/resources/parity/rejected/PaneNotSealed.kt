package rejected.paneNotSealed

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

@Pane(name = "p") abstract class P : NavDestination
@PaneItem(role = PaneRole.PRIMARY) @Destination data object A : P()
