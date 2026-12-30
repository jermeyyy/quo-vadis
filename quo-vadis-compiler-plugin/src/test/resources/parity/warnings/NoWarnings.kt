package warnings.noWarnings

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

@Tabs(name = "t") object T : NavDestination
@TabItem(parent = T::class, isDefault = true) @Destination(route = "noWarnings") data object A : NavDestination

@Destination(route = "item/{id}?page={page}")
data class Item(@Argument val id: String, @Argument(optional = true) val page: Int = 1) : NavDestination
