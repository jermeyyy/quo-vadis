package rejected.tabItemParentWithoutTabs

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

object T : NavDestination
@TabItem(parent = T::class) @Destination data object A : NavDestination
