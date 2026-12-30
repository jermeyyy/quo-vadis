package app

import androidx.compose.animation.*
import androidx.compose.runtime.*
import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.compose.scope.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination
import com.jermey.quo.vadis.core.navigation.navigator.Navigator

@Destination data object Home : NavDestination
@Destination data class Detail(@Argument val id: String) : NavDestination
@Destination data class Renamed(@Argument val id: String) : NavDestination
@Destination data object Plain : NavDestination
@Destination data object WithoutScreen : NavDestination
sealed class Box {
    @Destination companion object : NavDestination
}

@Screen(Home::class)
@Composable
fun HomeScreen(navigator: Navigator) {
    Log.calls += "Home $navigator " + remember { "remembered" }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Screen(Detail::class)
@Composable
internal fun DetailScreen(
    destination: Detail,
    navigator: Navigator,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    title: String = "default " + destination.id
) {
    Log.calls += "Detail ${destination.id} $navigator $sharedTransitionScope $animatedVisibilityScope $title"
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Screen(Renamed::class)
@Composable
fun RenamedScreen(nav: Navigator, animated: AnimatedVisibilityScope?, detail: Renamed, shared: SharedTransitionScope?) {
    Log.calls += "Renamed ${detail.id} $nav $animated $shared"
}

@Screen(Plain::class)
@Composable
fun PlainScreen(onSelect: (Int) -> Unit = {}, footer: @Composable () -> Unit = {}) {
    onSelect(1)
    footer()
    Log.calls += "Plain"
}

@Screen(Box.Companion::class)
@Composable
fun BoxScreen() {
    Log.calls += "Box"
}

@Screen(api.Remote::class)
@Composable
fun RemoteScreen(destination: api.Remote) {
    Log.calls += "Remote ${destination.id}"
}

@Tabs(name = "wrapped") object WrappedTabs : NavDestination
@TabItem(parent = WrappedTabs::class, isDefault = true) @Destination data object WrappedTab : NavDestination

@Pane(name = "wrappedPanes")
sealed class WrappedPanes : NavDestination {
    companion object

    @PaneItem(role = PaneRole.PRIMARY) @Destination data object Root : WrappedPanes()
}

@TabsContainer(WrappedTabs::class)
@Composable
fun TabsWrapper(scope: TabsContainerScope, onClose: () -> Unit = {}, content: @Composable () -> Unit) {
    onClose()
    Log.calls += "wrapper $scope"
    content()
}

@PaneContainer(WrappedPanes.Companion::class)
@Composable
fun PanesWrapper(body: @Composable () -> Unit, panes: PaneContainerScope) {
    Log.calls += "wrapper $panes"
    body()
}
