package rejected.tabsWithTwoDefaults

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

@Tabs(name = "t") object T : NavDestination
@TabItem(parent = T::class, isDefault = true) @Destination data object A : NavDestination
@TabItem(parent = T::class, isDefault = true) @Destination data object B : NavDestination
