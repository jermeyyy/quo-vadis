package app.tabs

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

@Tabs(name = "main") object MainTabs : NavDestination

@TabItem(parent = MainTabs::class)
@Destination(route = "settings")
data object Settings : NavDestination

@TabItem(parent = MainTabs::class, isDefault = true)
@Stack(name = "tabStack", startDestination = TabStack.Feed::class)
sealed class TabStack : NavDestination {
    @Destination data object Feed : TabStack()
    @Destination data object Other : TabStack()
}

@TabItem(parent = MainTabs::class)
@Tabs(name = "inner")
object InnerTabs : NavDestination

@TabItem(parent = InnerTabs::class) @Destination data object Inner : NavDestination

@Tabs(name = "noDefault") object NoDefault : NavDestination
@TabItem(parent = NoDefault::class) @Destination data object B : NavDestination
@TabItem(parent = NoDefault::class) @Destination object A : NavDestination

@Tabs(name = "arguments") data class WithArguments(@Argument val id: Int) : NavDestination
@TabItem(parent = WithArguments::class, isDefault = true) @Destination data object C : NavDestination

@Tabs(name = "withoutItems") object WithoutItems : NavDestination

@TabItem(parent = api.SharedTabs::class)
@Stack(name = "feature", startDestination = Feature.Start::class)
sealed class Feature : NavDestination {
    @Destination data object Start : Feature()
}

@TabItem(parent = api.EmptyTabs::class, isDefault = true) @Destination data object D : NavDestination
