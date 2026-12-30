package rejected.tabItemAsClass

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

@Tabs(name = "t") object T : NavDestination
@TabItem(parent = T::class) @Destination data class A(val id: String = "") : NavDestination
