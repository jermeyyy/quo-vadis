package api

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

@Tabs(name = "shared")
object SharedTabs : NavDestination

@TabItem(parent = SharedTabs::class, isDefault = true)
@Destination(route = "shared/home")
data object SharedHome : NavDestination

@Destination(route = "remote/{id}")
data class Remote(@Argument val id: String) : NavDestination

/** Only another module has tabs for it. */
@Tabs(name = "empty")
object EmptyTabs : NavDestination
