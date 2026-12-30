package warnings.tabsNestedDeeply

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

@Tabs(name = "a") object A : NavDestination
@TabItem(parent = A::class, isDefault = true) @Tabs(name = "b") object B : NavDestination
@TabItem(parent = B::class, isDefault = true) @Tabs(name = "c") object C : NavDestination
@TabItem(parent = C::class, isDefault = true) @Tabs(name = "d") object D : NavDestination
@TabItem(parent = D::class, isDefault = true) @Destination(route = "nested") data object E : NavDestination
