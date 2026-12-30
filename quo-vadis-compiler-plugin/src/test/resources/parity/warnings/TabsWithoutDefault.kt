package warnings.tabsWithoutDefault

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

@Tabs(name = "t") object T : NavDestination
@TabItem(parent = T::class) @Destination(route = "withoutDefault") data object A : NavDestination
