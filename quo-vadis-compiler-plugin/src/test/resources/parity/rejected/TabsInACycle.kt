package rejected.tabsInACycle

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

@TabItem(parent = B::class, isDefault = true) @Tabs(name = "a") object A : NavDestination
@TabItem(parent = A::class, isDefault = true) @Tabs(name = "b") object B : NavDestination
